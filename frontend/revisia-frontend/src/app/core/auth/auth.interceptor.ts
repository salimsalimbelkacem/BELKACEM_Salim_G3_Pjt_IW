import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { TokenStore } from './token-store.service';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(TokenStore).token();
  if (!token || request.headers.has('Authorization')) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
