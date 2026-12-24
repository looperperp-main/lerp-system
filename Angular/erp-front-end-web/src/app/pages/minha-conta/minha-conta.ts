import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { ButtonModule } from 'primeng/button';
import { InputText } from 'primeng/inputtext';
import { Breadcrumb } from '../../components/breadcrumb/breadcrumb';
import { LoginRecente, MinhaContaService } from './minha-conta.service';

@Component({
  selector: 'app-minha-conta',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, ButtonModule, InputText, Breadcrumb],
  templateUrl: './minha-conta.html',
  styleUrl: './minha-conta.scss',
})
export class MinhaConta implements OnInit {
  private service = inject(MinhaContaService);
  private router = inject(Router);
  private toast = inject(ToastrService);

  form = inject(FormBuilder).nonNullable.group({
    senhaAtual: ['', Validators.required],
    novaSenha: ['', [Validators.required, Validators.minLength(14)]],
    confirmacaoSenha: ['', Validators.required],
  });
  salvando = signal(false);
  logins = signal<LoginRecente[]>([]);
  carregando = signal(true);
  erroLogins = signal(false);

  ngOnInit() {
    this.service.logins().subscribe({
      next: (logins) => {
        this.logins.set(logins);
        this.carregando.set(false);
      },
      error: () => {
        this.erroLogins.set(true);
        this.carregando.set(false);
      },
    });
  }

  get senhasNaoConferem(): boolean {
    const { novaSenha, confirmacaoSenha } = this.form.getRawValue();
    return !!confirmacaoSenha && novaSenha !== confirmacaoSenha;
  }

  salvar() {
    if (this.form.invalid || this.senhasNaoConferem || this.salvando()) return;
    this.salvando.set(true);
    this.service.trocarSenha(this.form.getRawValue()).subscribe({
      next: () => {
        this.toast.success('Senha alterada. Entre novamente com a nova senha.');
        sessionStorage.clear();
        localStorage.clear();
        this.router.navigate(['/login']);
      },
      error: (err: HttpErrorResponse) => {
        this.salvando.set(false);
        // 429 já é avisado pelo interceptor; 423 (conta bloqueada) vem com outro corpo.
        this.toast.error(err.error?.message ?? 'Não foi possível alterar a senha.');
      },
    });
  }
}
