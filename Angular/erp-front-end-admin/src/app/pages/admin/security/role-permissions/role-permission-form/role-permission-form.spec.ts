import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { MessageService } from 'primeng/api';

import { RolePermissionsForm } from './role-permission-form';

describe('RolePermissionsForm', () => {
  it('agrupa por domínio e filtra pela busca', () => {
    TestBed.configureTestingModule({
      imports: [RolePermissionsForm],
      providers: [provideHttpClient(), MessageService],
    });
    const component = TestBed.createComponent(RolePermissionsForm).componentInstance;
    component.permissoes.set([
      { id: '1', domain: 'USER', code: 'USER_READ', description: 'Ler usuários' },
      { id: '2', domain: 'ROLE', code: 'ROLE_READ', description: 'Ler perfis' },
    ]);

    expect(component.grupos().map((g) => g.domain)).toEqual(['ROLE', 'USER']);

    component.busca.set('usuários');
    expect(component.grupos().map((g) => g.domain)).toEqual(['USER']);
  });
});
