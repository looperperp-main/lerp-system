export type TipoNovidade = 'novo' | 'melhoria' | 'correcao';

export interface Novidade {
  /** ISO yyyy-MM-dd */
  data: string;
  titulo: string;
  descricao: string;
  tipo: TipoNovidade;
}

/**
 * Fonte da verdade do changelog mostrado ao cliente final (página /web/novidades + card da sidebar).
 * Mais recente primeiro. Texto em PT-BR, sem jargão técnico — só o que o cliente percebe.
 * Toda PR com mudança visível ao cliente adiciona uma entrada aqui (o pre-push barra se faltar).
 */
export const CHANGELOG: Novidade[] = [
  {
    data: '2026-12-06',
    titulo: 'PIS e COFINS calculados na nota fiscal',
    descricao:
      'As notas de empresas do Lucro Presumido passam a sair com PIS e COFINS calculados pelas regras fiscais do sistema. Se o cálculo não puder ser feito para um item, a nota é bloqueada com um aviso para você revisar o cadastro do produto.',
    tipo: 'melhoria',
  },
  {
    data: '2026-12-06',
    titulo: 'Estabelecimento na lista de endereços da pessoa',
    descricao:
      'No cadastro de pessoas jurídicas com filial, a lista de endereços agora mostra a qual estabelecimento (matriz ou filial) cada endereço pertence.',
    tipo: 'melhoria',
  },
  {
    data: '2026-12-06',
    titulo: 'Nota fiscal no pedido de venda',
    descricao:
      'Ao faturar, o sistema emite a NF-e (produtos) e a NFS-e (serviços) e mostra no pedido a situação da nota, o protocolo e a chave de acesso. Se o envio falhar, você pode reenviar a nota pelo próprio pedido.',
    tipo: 'novo',
  },
  {
    data: '2026-12-06',
    titulo: 'Emissão de nota pela matriz ou por uma filial',
    descricao:
      'Ao faturar um pedido você escolhe qual estabelecimento emite a nota. Cada filial pode ter o próprio endereço cadastrado e o próprio certificado digital.',
    tipo: 'novo',
  },
  {
    data: '2026-12-06',
    titulo: 'Cadastro de produtos para empresas do Simples Nacional',
    descricao:
      'O cadastro de produtos agora pede os campos fiscais certos para o regime da sua empresa, e as notas do Simples Nacional passam a ser emitidas corretamente.',
    tipo: 'melhoria',
  },
  {
    data: '2026-09-26',
    titulo: 'Compras: do pedido ao recebimento',
    descricao:
      'Agora você acompanha o ciclo completo de compras — requisição, cotação, pedido ao fornecedor e recebimento da mercadoria — em um só lugar.',
    tipo: 'novo',
  },
  {
    data: '2026-09-26',
    titulo: 'Impostos mais precisos nas vendas entre estados',
    descricao:
      'O cálculo de ICMS e do diferencial de alíquota (DIFAL) em vendas para outro estado agora segue as regras vigentes.',
    tipo: 'melhoria',
  },
  {
    data: '2026-09-16',
    titulo: 'Controle de estoque',
    descricao:
      'Movimentações, saldos por depósito e inventário passam a ser registrados e consultados direto no sistema.',
    tipo: 'novo',
  },
];
