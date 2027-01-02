import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { PartnerSessionService } from '../services/partner-session.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  const session = inject(PartnerSessionService);
  const token = localStorage.getItem('partner_token');
  if (token) {
    req = req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }
  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      // 401 = token expirado ou inválido. Em /auth/ é senha errada: a tela de login trata.
      if (error.status === 401 && !req.url.includes('/auth/')) {
        session.logout();
        router.navigate(['/login']);
      }
      return throwError(() => error);
    }),
  );
};
