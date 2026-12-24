import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../../environments/environment';

export interface LoginRecente {
  data: string;
  sucesso: boolean;
}

export interface TrocarSenha {
  senhaAtual: string;
  novaSenha: string;
  confirmacaoSenha: string;
}

@Injectable({ providedIn: 'root' })
export class MinhaContaService {
  private http = inject(HttpClient);
  private api = `${environment.apiUrl}/auth/me`;

  trocarSenha(dados: TrocarSenha) {
    return this.http.patch<void>(`${this.api}/password`, dados);
  }

  logins() {
    return this.http.get<LoginRecente[]>(`${this.api}/logins`);
  }
}
