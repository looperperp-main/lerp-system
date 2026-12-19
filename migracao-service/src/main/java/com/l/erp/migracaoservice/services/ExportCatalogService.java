package com.l.erp.migracaoservice.services;

import com.l.erp.common.util.Constants;
import com.l.erp.migracaoservice.domain.CatalogTable;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Catálogo de tabelas exportáveis DESCOBERTO do information_schema a cada chamada: tabela nova com
 * tenant_id nos schemas de {@link Constants#EXPORT_SCHEMAS} entra sozinha, e tabela que não existe
 * naquele banco (ex.: migration de outra branch ainda não aplicada) simplesmente não aparece — o
 * export nunca quebra por catálogo desatualizado.
 *
 * Isolamento por tenant é inegociável: tabela sem tenant_id só entra se tiver FK de coluna única
 * para uma tabela do escopo que tenha; senão é pulada (ponytail: um nível de FK, suficiente hoje).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExportCatalogService {

    private static final String SQL_COLUNAS = """
            SELECT c.table_schema, c.table_name, c.column_name
              FROM information_schema.columns c
              JOIN information_schema.tables t
                ON t.table_schema = c.table_schema AND t.table_name = c.table_name AND t.table_type = 'BASE TABLE'
             WHERE c.table_schema IN (:schemas)
             ORDER BY c.table_schema, c.table_name, c.ordinal_position""";

    // pg_constraint (e não information_schema): constraint_name repetido entre tabelas do mesmo schema misturava FKs no
    // join por nome. Aqui o join é por oid da tabela. Só FK de uma coluna: com FK composta não há filtro por tenant simples.
    private static final String SQL_FKS = """
            SELECT n.nspname AS table_schema, c.relname AS table_name, a.attname AS column_name,
                   fn.nspname AS ref_schema, fc.relname AS ref_table, fa.attname AS ref_column
              FROM pg_constraint k
              JOIN pg_class c ON c.oid = k.conrelid
              JOIN pg_namespace n ON n.oid = c.relnamespace
              JOIN pg_class fc ON fc.oid = k.confrelid
              JOIN pg_namespace fn ON fn.oid = fc.relnamespace
              JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = k.conkey[1]
              JOIN pg_attribute fa ON fa.attrelid = k.confrelid AND fa.attnum = k.confkey[1]
             WHERE k.contype = 'f' AND n.nspname IN (:schemas) AND cardinality(k.conkey) = 1""";

    private final JdbcClient jdbc;
    private final MeterRegistry metricas;

    public List<CatalogTable> descobrir() {
        Map<String, Set<String>> colunas = lerColunas();
        Map<String, String[]> fks = lerFks();

        Map<String, String> filtros = resolverFiltros(colunas, fks);
        List<CatalogTable> catalogo = new ArrayList<>();
        for (Map.Entry<String, Set<String>> e : colunas.entrySet()) {
            String chave = e.getKey();
            if (Constants.EXPORT_TABELAS_EXCLUIDAS.contains(chave)) continue;
            String[] partes = chave.split("\\.", 2);
            String filtro = filtros.get(chave);
            if (filtro == null) {
                // WARN: tabela nova que não dá para isolar por tenant some do export; alguém precisa ver (ou excluí-la de propósito).
                log.warn("Tabela {} fora do catálogo de export: sem tenant_id e sem FK de coluna única até uma tabela com tenant_id", chave);
                continue;
            }
            alertarColunasSensiveis(chave, e.getValue());
            String dateColumn = Constants.EXPORT_COLUNAS_DATA.stream().filter(e.getValue()::contains).findFirst().orElse(null);
            catalogo.add(new CatalogTable(partes[0], partes[1], rotuloGrupo(partes[0]), humanizar(partes[1]), filtro, dateColumn));
        }
        catalogo.sort(Comparator.comparing(CatalogTable::schema).thenComparing(CatalogTable::table));
        return catalogo;
    }

    /** Não remove a coluna (mudaria o conteúdo do export): só avisa, para a tabela ser revisada e, se for segredo, entrar em EXPORT_TABELAS_EXCLUIDAS. */
    private void alertarColunasSensiveis(String tabela, Set<String> colunas) {
        for (String coluna : colunas) {
            String minuscula = coluna.toLowerCase(java.util.Locale.ROOT);
            if (Constants.EXPORT_COLUNAS_SENSIVEIS.stream().anyMatch(minuscula::contains)) {
                log.warn("Tabela {} exporta a coluna {}, que parece segredo: revise ou inclua a tabela em EXPORT_TABELAS_EXCLUIDAS", tabela, coluna);
                metricas.counter(Constants.EXPORT_METRICA_COLUNA_SENSIVEL, "tabela", tabela).increment();
            }
        }
    }

    /**
     * Filtro de tenant por tabela (fragmento SQL com um {@code ?}). Tabela com tenant_id filtra direto; as demais herdam
     * do pai por FK de coluna única, em qualquer profundidade (neta, bisneta...): repete até nenhuma tabela nova resolver.
     * Pai excluído (segredo) nunca serve de âncora. Tabela sem filtro fica fora do mapa.
     */
    private Map<String, String> resolverFiltros(Map<String, Set<String>> todas, Map<String, String[]> fks) {
        Map<String, String> filtros = new LinkedHashMap<>();
        todas.forEach((chave, cols) -> {
            if (cols.contains(Constants.EXPORT_COLUNA_TENANT)) filtros.put(chave, aspas(Constants.EXPORT_COLUNA_TENANT) + " = ?");
        });
        boolean mudou = true;
        while (mudou) {                                  // termina: cada volta resolve ao menos uma tabela nova ou para
            mudou = false;
            for (Map.Entry<String, String[]> fk : fks.entrySet()) {
                // chave = "schema.tabela.coluna"; valor = {refSchema, refTabela, refColuna}
                int ponto = fk.getKey().lastIndexOf('.');
                String tabela = fk.getKey().substring(0, ponto);
                String[] ref = fk.getValue();
                String pai = ref[0] + "." + ref[1];
                if (filtros.containsKey(tabela) || Constants.EXPORT_TABELAS_EXCLUIDAS.contains(tabela)
                        || Constants.EXPORT_TABELAS_EXCLUIDAS.contains(pai) || !filtros.containsKey(pai) || !todas.containsKey(tabela)) {
                    continue;
                }
                filtros.put(tabela, aspas(fk.getKey().substring(ponto + 1)) + " IN (SELECT " + aspas(ref[2]) + " FROM "
                        + aspas(ref[0]) + "." + aspas(ref[1]) + " WHERE " + filtros.get(pai) + ")");
                mudou = true;
            }
        }
        return filtros;
    }

    private Map<String, Set<String>> lerColunas() {
        Map<String, Set<String>> mapa = new LinkedHashMap<>();
        for (Map<String, Object> r : jdbc.sql(SQL_COLUNAS).param("schemas", Constants.EXPORT_SCHEMAS).query().listOfRows()) {
            mapa.computeIfAbsent(r.get("table_schema") + "." + r.get("table_name"), k -> new LinkedHashSet<>())
                    .add((String) r.get("column_name"));
        }
        return mapa;
    }

    private Map<String, String[]> lerFks() {
        Map<String, String[]> mapa = new LinkedHashMap<>();
        for (Map<String, Object> r : jdbc.sql(SQL_FKS).param("schemas", Constants.EXPORT_SCHEMAS).query().listOfRows()) {
            mapa.putIfAbsent(r.get("table_schema") + "." + r.get("table_name") + "." + r.get("column_name"),
                    new String[]{(String) r.get("ref_schema"), (String) r.get("ref_table"), (String) r.get("ref_column")});
        }
        return mapa;
    }

    /** Identificador SQL entre aspas; os nomes vêm do catálogo do banco, nunca do usuário. */
    public static String aspas(String identificador) {
        return "\"" + identificador.replace("\"", "\"\"") + "\"";
    }

    /** "pedido_compra_item" → "Pedido compra item" (rótulo de fallback; o front pode refinar). */
    public static String humanizar(String tabela) {
        String s = tabela.replace('_', ' ');
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }

    static String rotuloGrupo(String schema) {
        return "emissao".equals(schema) ? Constants.EXPORT_GRUPO_EMISSAO_ROTULO : humanizar(schema);
    }
}
