import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { ToastrService } from 'ngx-toastr';

import { MinhaConta } from './minha-conta';
import { MinhaContaService } from './minha-conta.service';

describe('MinhaConta', () => {
  it('não envia quando a confirmação não confere', () => {
    TestBed.configureTestingModule({
      imports: [MinhaConta],
      providers: [provideHttpClient(), provideRouter([]), { provide: ToastrService, useValue: {} }],
    });
    const component = TestBed.createComponent(MinhaConta).componentInstance;
    const spy = vi.spyOn(TestBed.inject(MinhaContaService), 'trocarSenha');

    component.form.setValue({
      senhaAtual: 'atual',
      novaSenha: 'Senha-nova-123456',
      confirmacaoSenha: 'outra',
    });
    component.salvar();

    expect(spy).not.toHaveBeenCalled();
  });
});
