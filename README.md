# RévisIA

Application web permettant à un enseignant de transformer un cours PDF en quiz généré par IA, de le valider avant publication, puis aux étudiants de le passer avec correction immédiate et explications IA en streaming pour les questions ratées.

**Principe : l’IA propose, l’enseignant décide.** Aucune question générée n’est visible par les étudiants avant validation et publication par l’enseignant.

## Fonctionnalités

- **Enseignant** : déposer un PDF, choisir la difficulté et le nombre de questions (5 à 20), recevoir le brouillon généré, modifier/supprimer les questions, publier le quiz, consulter les résultats (moyenne, questions les plus ratées).
- **Étudiant** : parcourir les quiz publiés, passer un quiz, obtenir le score immédiatement avec le détail par question, demander une explication IA en streaming pour chaque question ratée.
- **Rôles** : `TEACHER` et `STUDENT`.

## Architecture

Microservices Spring Boot derrière une gateway, avec PostgreSQL (un schéma par service métier) et RabbitMQ pour la génération asynchrone.

| Service | Rôle |
|---|---|
| `config-service` (8888) | Configuration centralisée (Spring Cloud Config) |
| `discovery-service` (8761) | Registre de services Eureka |
| `gateway-service` (8080) | Routage, validation JWT, CORS, proxy SSE/WebSocket |
| `auth-service` | Utilisateurs, inscription, connexion, JWT |
| `course-service` | Dépôt de PDF, extraction de texte (PDFBox) |
| `quiz-service` | Quiz/questions, génération, publication, notifications |
| `attempt-service` | Tentatives, correction, statistiques |
| `ai-service` | Génération de quiz et explications (provider local Ollama, OpenAI ou mock), gRPC, audit |

Protocoles : REST (écriture/upload), GraphQL (lecture), RabbitMQ (génération asynchrone, repli gRPC synchrone), SSE (explications), WebSocket (notification « brouillon prêt »). Authentification par JWT validé à la gateway et propagé aux services.

## Stack

Java 21, Spring Boot 3.3 / Spring Cloud 2023, PostgreSQL 16, RabbitMQ 3.13, Angular 22 / Material, Docker Compose.

## Démarrage

Prérequis : Docker avec Compose v2 (au moins 6 Go de RAM conseillés).

```bash
cp .env.example .env   # ajuster les secrets si besoin
docker compose up --build
```

Accès :

| Service | URL |
|---|---|
| Application | http://localhost:4200 |
| Gateway API | http://localhost:8080 |
| Eureka | http://localhost:8761 |
| RabbitMQ | http://localhost:15672 (`revisia` / `revisia`) |

Comptes de test (créés si `SEED_ENABLED=true`) :

| Rôle | Email | Mot de passe |
|---|---|---|
| Enseignant | `teacher1@revisia.local` | `Teacher123!` |
| Étudiant | `student1@revisia.local` | `Student123!` |

Le fournisseur IA par défaut est un fournisseur cloud compatible OpenAI (`AI_PROVIDER=openai`, modèle `gpt-4o-mini`) : aucun appel réel n'a lieu sans clé API. L'enseignant configure son propre fournisseur dans **Moteur IA** (`/teacher/settings`) : URL de base, modèle et clé API (chiffrée côté serveur, jamais réaffichée). Sans clé joignable, la génération retombe automatiquement sur le mock hors-ligne déterministe.

## Développement

```bash
# Backend
cd backend && mvn test

# Frontend
cd frontend/revisia-frontend && npm install && npm start   # proxy vers la gateway :8080
cd frontend/revisia-frontend && npm test
```

Tests : 81 tests backend (`mvn test`) et 15 tests frontend (`npm test`), plus la collection E2E Bruno dans `docs/e2e/`.

## Variables d’environnement principales

Voir `.env.example` : `JWT_SECRET`, `JWT_EXPIRATION`, `INTERNAL_SECRET`, `AI_PROVIDER`, `AI_MODEL`, `OPENAI_BASE_URL`, `OPENAI_API_KEY`, `AI_SETTINGS_SECRET`, `AI_FALLBACK_TO_MOCK`, `SEED_ENABLED`.

## Structure

```text
backend/                 # microservices Spring Boot
frontend/revisia-frontend/  # application Angular
docs/                    # rapport et contrats d’API
docker-compose.yml
.env.example
```
