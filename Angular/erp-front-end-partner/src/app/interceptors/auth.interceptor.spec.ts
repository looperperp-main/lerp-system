import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  function responder401(url: string) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    localStorage.setItem('partner_token', 'token');

    TestBed.inject(HttpClient)
      .get(url)
      .subscribe({ error: () => {} });
    TestBed.inject(HttpTestingController)
      .expectOne(url)
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    return navigate;
  }

  afterEach(() => localStorage.clear());

  it('encerra a sessão e volta ao login no 401', () => {
    const navigate = responder401('/partner/api/v1/partners/me');

    expect(localStorage.getItem('partner_token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('não interfere no 401 do próprio login', () => {
    const navigate = responder401('/auth/partner/login');

    expect(localStorage.getItem('partner_token')).toBe('token');
    expect(navigate).not.toHaveBeenCalled();
  });
});
