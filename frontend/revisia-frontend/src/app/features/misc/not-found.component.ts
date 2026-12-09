import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-not-found',
  imports: [MatButtonModule, MatIconModule, RouterLink],
  template: `
    <section class="page not-found">
      <div class="surface-card panel">
        <mat-icon>{{ forbidden() ? 'lock' : 'explore_off' }}</mat-icon>
        <h1>{{ forbidden() ? 'Accès refusé' : 'Page introuvable' }}</h1>
        <p class="muted">
          @if (forbidden()) {
            Votre rôle ne donne pas accès à cette page.
          } @else {
            Le lien demandé n’existe pas ou a été déplacé.
          }
        </p>
        <a mat-flat-button color="primary" [routerLink]="homePath">
          <mat-icon>home</mat-icon>
          Retour à l’accueil
        </a>
      </div>
    </section>
  `,
  styles: `
    .panel {
      display: grid;
      place-items: center;
      gap: 12px;
      padding: 64px 28px;
      text-align: center;
    }

    .panel .mat-icon {
      width: 64px;
      height: 64px;
      color: var(--revisia-primary);
      font-size: 64px;
    }

    h1 {
      margin: 0;
    }

    p {
      margin: 0;
    }
  `,
})
export class NotFoundComponent {
  private readonly route = inject(ActivatedRoute);
  protected readonly auth = inject(AuthService);

  readonly forbidden = computed(() => this.route.snapshot.data['forbidden'] === true);
  readonly homePath = this.auth.homePath();
}
