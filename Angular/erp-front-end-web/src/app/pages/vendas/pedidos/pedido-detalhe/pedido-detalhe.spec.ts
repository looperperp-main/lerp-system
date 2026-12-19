import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { PedidoDetalhe } from './pedido-detalhe';
import { PedidoService } from '../pedido.service';
import { Pedido, DocumentoFiscal } from '../pedido.model';
import { ClientesService } from '../../../cadastros/cliente/clientes.service';
import { VendedorService } from '../../../cadastros/vendedores/vendedor.service';
import { CondPagamentoService } from '../../../cadastros/cond-pagamento/cond-pagamento.service';
import { ProdutoService } from '../../../cadastros/produtos/produto.service';
import { DepositoService } from '../../../cadastros/deposito/deposito.service';
import { TransportadoraService } from '../../../cadastros/transportadoras/transportadora.service';
import { EstabelecimentoService } from '../../../cadastros/estabelecimento/estabelecimento.service';

const vazio = () => of({ content: [] });

const MATRIZ = {
  id: 'e-matriz',
  ativo: true,
  matriz: true,
  proprio: true,
  ordem: 1,
  cnpjCompleto: '11222333000181',
};
const FILIAL = {
  id: 'e-filial',
  ativo: true,
  matriz: false,
  proprio: false,
  ordem: 2,
  cnpjCompleto: '11222333000262',
};

function pedidoBase(extra: Partial<Pedido> = {}): Pedido {
  return { id: 'p1', status: 'FATURADO', itens: [], ...extra } as Pedido;
}

// jsdom não tem ResizeObserver e o PrimeNG (Select/Dialog) usa
(globalThis as any).ResizeObserver ??= class {
  observe() {}
  unobserve() {}
  disconnect() {}
};

describe('PedidoDetalhe', () => {
  let fixture: ComponentFixture<PedidoDetalhe>;
  let component: PedidoDetalhe;
  let pedidoService: {
    buscarPorId: ReturnType<typeof vi.fn>;
    buscarDocumentoFiscal: ReturnType<typeof vi.fn>;
    faturar: ReturnType<typeof vi.fn>;
    reenviarNota: ReturnType<typeof vi.fn>;
  };

  async function montar(
    pedido: Pedido,
    estabelecimentos = [MATRIZ],
    documento?: Partial<DocumentoFiscal>,
  ) {
    pedidoService = {
      buscarPorId: vi.fn().mockReturnValue(of(pedido)),
      buscarDocumentoFiscal: vi.fn().mockReturnValue(of(documento ?? {})),
      faturar: vi.fn().mockReturnValue(of(pedido)),
      reenviarNota: vi.fn().mockReturnValue(of(pedido)),
    };
    await TestBed.configureTestingModule({
      imports: [PedidoDetalhe],
      providers: [
        provideRouter([]),
        MessageService,
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { paramMap: { get: () => 'p1' } },
            // o Breadcrumb do layout lê route.root.firstChild.snapshot.data
            root: { firstChild: null, snapshot: { data: {} } },
          },
        },
        { provide: PedidoService, useValue: pedidoService },
        { provide: ClientesService, useValue: { getAll: vazio } },
        { provide: VendedorService, useValue: { getAll: vazio } },
        { provide: CondPagamentoService, useValue: { listar: vazio } },
        { provide: ProdutoService, useValue: { getAll: vazio } },
        { provide: DepositoService, useValue: { listar: vazio } },
        { provide: TransportadoraService, useValue: { getAll: vazio } },
        {
          provide: EstabelecimentoService,
          useValue: {
            buscarProprio: () => of({ pessoaId: 'pes1', crt: 1 }),
            listar: () => of(estabelecimentos),
          },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(PedidoDetalhe);
    component = fixture.componentInstance;
    fixture.detectChanges();
  }

  describe('painel "Nota fiscal"', () => {
    it('não cria linha quando o pedido não tem emissão', async () => {
      await montar(pedidoBase({ status: 'CONFIRMADO' }));
      expect(component.notas()).toEqual([]);
      expect(pedidoService.buscarDocumentoFiscal).not.toHaveBeenCalled();
    });

    it('consulta o documento e mostra número, protocolo e chave da NF-e', async () => {
      await montar(pedidoBase({ documentoFiscalId: 'd1', statusEmissao: 'ENVIADO' }), [MATRIZ], {
        numero: 8,
        serie: '1',
        status: 'AUTORIZADO',
        protocolo: '131260154265050',
        chaveAcesso: '3'.repeat(44),
      });
      expect(pedidoService.buscarDocumentoFiscal).toHaveBeenCalledWith('d1');
      const nota = component.notas()[0];
      expect(nota.titulo).toBe('NF-e (mercadorias)');
      expect(nota.carregando).toBe(false);
      expect(nota.documento?.status).toBe('AUTORIZADO');
      const texto = (fixture.nativeElement as HTMLElement).textContent ?? '';
      expect(texto).toContain('131260154265050');
      expect(texto).toContain('3'.repeat(44));
    });

    it('pedido misto mostra NF-e e NFS-e', async () => {
      await montar(
        pedidoBase({
          documentoFiscalId: 'd1',
          statusEmissao: 'ENVIADO',
          documentoFiscalNfseId: 'd2',
          statusEmissaoNfse: 'ENVIADO',
        }),
      );
      expect(component.notas().map((n) => n.titulo)).toEqual([
        'NF-e (mercadorias)',
        'NFS-e (serviços)',
      ]);
    });

    it('falha na consulta marca erro na linha e não derruba a tela', async () => {
      await montar(pedidoBase({ documentoFiscalId: 'd1', statusEmissao: 'ENVIADO' }));
      pedidoService.buscarDocumentoFiscal.mockReturnValue(
        throwError(() => new Error('fora do ar')),
      );
      component['carregarNotas'](pedidoBase({ documentoFiscalId: 'd1', statusEmissao: 'ENVIADO' }));
      expect(component.notas()[0].erro).toBe(true);
      expect(component.notas()[0].carregando).toBe(false);
    });

    it('FALHA_ENVIO sem documento mostra a linha com a mensagem do envio', async () => {
      await montar(
        pedidoBase({ statusEmissao: 'FALHA_ENVIO', mensagemEmissao: 'emissão indisponível' }),
      );
      const nota = component.notas()[0];
      expect(nota.carregando).toBe(false);
      expect(nota.mensagemEnvio).toBe('emissão indisponível');
      expect(pedidoService.buscarDocumentoFiscal).not.toHaveBeenCalled();
    });
  });

  describe('atualizarNotas', () => {
    it('recarrega pedido e documento; botão some quando a nota é final', async () => {
      await montar(pedidoBase({ documentoFiscalId: 'd1', statusEmissao: 'ENVIADO' }), [MATRIZ], {
        status: 'RASCUNHO',
      });
      expect(component.podeAtualizarNotas()).toBe(true);
      pedidoService.buscarDocumentoFiscal.mockReturnValue(
        of({ numero: 8, serie: '1', status: 'AUTORIZADO' }),
      );
      component.atualizarNotas();
      expect(pedidoService.buscarPorId).toHaveBeenCalledTimes(2);
      expect(component.atualizandoNotas()).toBe(false);
      expect(component.podeAtualizarNotas()).toBe(false);
    });
  });

  describe('faturar: diálogo de emitente', () => {
    it('com um só estabelecimento fatura direto, sem abrir o diálogo', async () => {
      await montar(pedidoBase({ status: 'EXPEDIDO' }), [MATRIZ]);
      component.abrirFaturar();
      expect(component.displayFaturarDialog).toBe(false);
      expect(pedidoService.faturar).toHaveBeenCalledWith('p1', null);
    });

    it('com matriz e filial abre o diálogo sugerindo a matriz própria', async () => {
      await montar(pedidoBase({ status: 'EXPEDIDO' }), [MATRIZ, FILIAL]);
      component.abrirFaturar();
      expect(component.displayFaturarDialog).toBe(true);
      expect(component.faturarForm.value.estabelecimentoId).toBe('e-matriz');
      expect(pedidoService.faturar).not.toHaveBeenCalled();
    });

    it('sugere o estabelecimento do depósito do pedido expedido', async () => {
      await montar(pedidoBase({ status: 'EXPEDIDO', depositoId: 'dep1' }), [MATRIZ, FILIAL]);
      component.depositoEstabelecimento.set('dep1', 'e-filial');
      component.abrirFaturar();
      expect(component.faturarForm.value.estabelecimentoId).toBe('e-filial');
    });

    it('confirmar envia o emitente escolhido e fecha o diálogo', async () => {
      await montar(pedidoBase({ status: 'EXPEDIDO' }), [MATRIZ, FILIAL]);
      component.abrirFaturar();
      component.faturarForm.setValue({ estabelecimentoId: 'e-filial' });
      component.confirmarFaturamento();
      expect(pedidoService.faturar).toHaveBeenCalledWith('p1', 'e-filial');
      expect(component.displayFaturarDialog).toBe(false);
    });

    it('emitenteDaNota só aparece com mais de um estabelecimento', async () => {
      await montar(pedidoBase({ estabelecimentoId: 'e-filial' }), [MATRIZ]);
      expect(component.emitenteDaNota()).toBeNull();
    });

    it('emitenteDaNota mostra a filial escolhida no faturamento', async () => {
      await montar(pedidoBase({ estabelecimentoId: 'e-filial' }), [MATRIZ, FILIAL]);
      expect(component.emitenteDaNota()).toContain('Filial 2');
    });
  });

  describe('podeReenviarNota', () => {
    it('só com pedido FATURADO e envio em FALHA_ENVIO (NF-e ou NFS-e)', async () => {
      await montar(pedidoBase({ statusEmissao: 'FALHA_ENVIO' }));
      expect(component.podeReenviarNota()).toBe(true);

      component.pedido.set(pedidoBase({ statusEmissaoNfse: 'FALHA_ENVIO' }));
      expect(component.podeReenviarNota()).toBe(true);
    });

    it('nota já enviada não se reenvia', async () => {
      await montar(pedidoBase({ statusEmissao: 'ENVIADO' }));
      expect(component.podeReenviarNota()).toBe(false);
    });

    it('pedido não faturado não reenvia mesmo com FALHA_ENVIO', async () => {
      await montar(pedidoBase({ status: 'EXPEDIDO', statusEmissao: 'FALHA_ENVIO' }));
      expect(component.podeReenviarNota()).toBe(false);
    });

    it('reenviarNota chama o serviço e recarrega o painel', async () => {
      await montar(pedidoBase({ statusEmissao: 'FALHA_ENVIO' }));
      const reenviado = pedidoBase({ documentoFiscalId: 'd9', statusEmissao: 'ENVIADO' });
      pedidoService.reenviarNota.mockReturnValue(of(reenviado));
      component.reenviarNota();
      expect(pedidoService.reenviarNota).toHaveBeenCalledWith('p1');
      expect(component.pedido()).toBe(reenviado);
      expect(component.processando()).toBe(false);
      expect(pedidoService.buscarDocumentoFiscal).toHaveBeenCalledWith('d9');
    });

    it('conta como ação disponível (o botão aparece só quando há o que reenviar)', async () => {
      await montar(pedidoBase({ statusEmissao: 'ENVIADO' }));
      expect(component.temAcaoDisponivel()).toBe(false);
      component.pedido.set(pedidoBase({ statusEmissao: 'FALHA_ENVIO' }));
      expect(component.temAcaoDisponivel()).toBe(true);
    });
  });
});
