import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';

const TOKEN_KEY = 'skillmatch.jwt';
const USER_KEY = 'skillmatch.user';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const isKeycloakCall = request.url.includes('/protocol/openid-connect/');
  const token = isKeycloakCall ? null : localStorage.getItem(TOKEN_KEY);
  const authenticatedRequest = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;
  return next(authenticatedRequest).pipe(
    catchError((error: unknown) => {
      const isAuthCall = request.url.includes('/api/auth/') || isKeycloakCall;
      if (error instanceof HttpErrorResponse && error.status === 401 && !isAuthCall) {
        const hadSession = !!localStorage.getItem(TOKEN_KEY);
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_KEY);
        if (hadSession) {
          window.dispatchEvent(new CustomEvent('skillmatch:session-expired'));
        }
      }
      return throwError(() => error);
    })
  );
};
