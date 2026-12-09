import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { GraphqlRequestError, GraphqlService } from './graphql.service';

describe('GraphqlService', () => {
  let httpMock: HttpTestingController;
  let service: GraphqlService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    service = TestBed.inject(GraphqlService);
  });

  afterEach(() => httpMock.verify());

  it('returns GraphQL data', async () => {
    const resultPromise = firstValueFrom(
      service.query<{ greeting: string }>('/graphql/test', 'query { greeting }'),
    );
    httpMock.expectOne('/graphql/test').flush({ data: { greeting: 'Bonjour' } });
    await expect(resultPromise).resolves.toEqual({ greeting: 'Bonjour' });
  });

  it('throws a typed error when GraphQL returns errors', async () => {
    const resultPromise = firstValueFrom(
      service.query<{ greeting: string }>('/graphql/test', 'query { greeting }'),
    );
    httpMock.expectOne('/graphql/test').flush({ errors: [{ message: 'Resolver failed' }] });

    await expect(resultPromise).rejects.toBeInstanceOf(GraphqlRequestError);
    await expect(resultPromise).rejects.toThrow('Resolver failed');
  });
});
