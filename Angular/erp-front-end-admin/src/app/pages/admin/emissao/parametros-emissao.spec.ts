import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ParametrosEmissao } from './parametros-emissao';

const resposta = {
  valores: { versaoLeiaute: null, sefinHomologacao: null, sefinProducao: null, ambiente: null },
  padroes: { versaoLeiaute: '1.02', sefinHomologacao: 'h', sefinProducao: 'p', ambiente: null },
};

describe('ParametrosEmissao', () => {
  function criar() {
    TestBed.configureTestingModule({
      imports: [ParametrosEmissao],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(ParametrosEmissao);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne((r) => r.method === 'GET').flush(resposta);
    return { componente: fixture.componentInstance, http };
  }

  it('só salva produção depois da confirmação', () => {
    const { componente, http } = criar();
    componente.form.ambiente = 'PRODUCAO';

    componente.salvar();
    http.expectNone((r) => r.method === 'PUT');

    componente.confirmaProducao = true;
    componente.salvar();
    expect(http.expectOne((r) => r.method === 'PUT').request.body.ambiente).toBe('PRODUCAO');
  });

  it('mostra a mensagem do servidor quando a gravação falha', () => {
    const { componente, http } = criar();

    componente.salvar();
    http
      .expectOne((r) => r.method === 'PUT')
      .flush({ message: 'Versão do leiaute inválida' }, { status: 400, statusText: 'Bad Request' });

    expect(componente.erro()).toBe('Versão do leiaute inválida');
  });
});
