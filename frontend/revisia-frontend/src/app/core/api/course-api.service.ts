import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Course, PageResponse } from './api.models';
import { apiUrl } from './api-config';
import { GRAPHQL_ENDPOINTS, GraphqlService } from './graphql.service';

const COURSE_FIELDS = `
  id ownerId title description originalFilename fileSize pageCount createdAt
`;

@Injectable({ providedIn: 'root' })
export class CourseApiService {
  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphqlService);

  myCourses(page = 0, size = 20): Observable<PageResponse<Course>> {
    return this.graphql
      .query<{ myCourses: PageResponse<Course> }>(
        GRAPHQL_ENDPOINTS.courses,
        `query MyCourses($page: Int!, $size: Int!) {
          myCourses(page: $page, size: $size) {
            content { ${COURSE_FIELDS} }
            page size totalElements totalPages
          }
        }`,
        { page, size },
      )
      .pipe(map((data) => data.myCourses));
  }

  courses(page = 0, size = 20, search?: string | null): Observable<PageResponse<Course>> {
    return this.graphql
      .query<{ courses: PageResponse<Course> }>(
        GRAPHQL_ENDPOINTS.courses,
        `query Courses($page: Int!, $size: Int!, $search: String) {
          courses(page: $page, size: $size, search: $search) {
            content { ${COURSE_FIELDS} }
            page size totalElements totalPages
          }
        }`,
        { page, size, search: search || null },
      )
      .pipe(map((data) => data.courses));
  }

  getCourse(id: string): Observable<Course> {
    return this.http.get<Course>(apiUrl(`/api/courses/${id}`));
  }

  uploadCourse(formData: FormData): Observable<Course> {
    return this.http.post<Course>(apiUrl('/api/courses'), formData);
  }
}
