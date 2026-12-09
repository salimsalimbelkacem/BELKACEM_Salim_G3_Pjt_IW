package com.revisia.course.seed;

import com.revisia.course.entity.Course;
import com.revisia.course.repository.CourseRepository;
import com.revisia.course.service.CourseStorage;
import com.revisia.course.service.PdfContent;
import com.revisia.course.service.PdfTextExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class CourseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CourseSeeder.class);

    private final CourseRepository courses;
    private final CourseStorage storage;
    private final PdfTextExtractor extractor;
    private final SeedPdfFactory pdfFactory;

    public CourseSeeder(
            CourseRepository courses,
            CourseStorage storage,
            PdfTextExtractor extractor,
            SeedPdfFactory pdfFactory
    ) {
        this.courses = courses;
        this.storage = storage;
        this.extractor = extractor;
        this.pdfFactory = pdfFactory;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<SeedCourse> seeds = seedCourses();
        int created = 0;
        for (int i = 0; i < seeds.size(); i++) {
            SeedCourse seed = seeds.get(i);
            UUID courseId = SeedIds.id("course", i + 1);
            if (courses.existsById(courseId)) {
                continue;
            }
            byte[] pdf = pdfFactory.create(seed.title(), seed.body());
            PdfContent content = extractor.extract(pdf);
            String storageKey = storage.store(pdf, courseId);
            Course course = new Course(
                    courseId,
                    SeedIds.id("teacher", seed.ownerIndex()),
                    seed.title(),
                    seed.description(),
                    "cours-" + (i + 1) + ".pdf",
                    "application/pdf",
                    pdf.length,
                    storageKey,
                    content.text(),
                    content.pageCount(),
                    Instant.now().minus(Duration.ofDays(60L - i * 5L))
            );
            courses.save(course);
            created++;
        }
        log.info("Course seed completed: {} course(s) created", created);
    }

    private List<SeedCourse> seedCourses() {
        return List.of(
                new SeedCourse(
                        "Introduction aux réseaux informatiques",
                        "Les fondamentaux des réseaux, du modèle OSI à la pile TCP/IP.",
                        """
                        Un réseau informatique relie des équipements afin de partager des ressources et des données. Le modèle OSI découpe la communication en sept couches, de la couche physique aux applications. La pile TCP/IP regroupe ces fonctions en quatre couches et sert de base à Internet.
                        Une adresse IP identifie une interface sur un réseau. Le protocole TCP assure une transmission fiable et ordonnée, tandis que UDP privilégie la rapidité sans garantie de livraison. Les routeurs choisissent un chemin entre les réseaux et les commutateurs relaient les trames dans un réseau local.
                        Le DNS traduit les noms de domaine en adresses IP. Le protocole HTTP permet aux navigateurs de demander des pages web. La sécurité repose notamment sur TLS, les pare-feu et la segmentation du réseau.
                        """,
                        1
                ),
                new SeedCourse(
                        "Bases de données relationnelles",
                        "Modélisation, SQL, normalisation et transactions dans un SGBD relationnel.",
                        """
                        Une base de données relationnelle organise les informations en tables composées de lignes et de colonnes. Une clé primaire identifie de manière unique chaque ligne, tandis qu'une clé étrangère référence une ligne d'une autre table.
                        Le langage SQL permet de créer des tables, d'insérer des données et d'effectuer des requêtes. SELECT filtre, trie et agrège les résultats. JOIN combine plusieurs tables à partir de leurs relations.
                        La normalisation réduit la redondance et évite les anomalies de mise à jour. Les propriétés ACID garantissent des transactions fiables. Les index accélèrent les recherches au prix d'un coût supplémentaire lors des écritures.
                        """,
                        1
                ),
                new SeedCourse(
                        "Programmation orientée objet en Java",
                        "Classes, héritage, polymorphisme et collections en Java.",
                        """
                        La programmation orientée objet regroupe les données et les comportements dans des classes. Un objet est une instance de classe. L'encapsulation protège l'état interne grâce à des attributs privés et des méthodes publiques.
                        L'héritage permet de spécialiser une classe existante. Le polymorphisme autorise une même référence à désigner plusieurs types concrets. Une interface définit un contrat que les classes implémentent.
                        Java propose des collections comme List, Set et Map pour organiser les objets. Les exceptions signalent les erreurs et permettent de séparer le traitement normal des cas d'échec. Les tests unitaires vérifient le comportement des classes isolément.
                        """,
                        1
                ),
                new SeedCourse(
                        "Algorithmique et complexité",
                        "Structures de données, algorithmes de tri et notation Big O.",
                        """
                        Un algorithme est une suite d'instructions finies qui transforme des entrées en résultats. La complexité mesure l'évolution du temps d'exécution et de la mémoire utilisée lorsque la taille des données augmente.
                        La notation Big O décrit la croissance asymptotique d'un algorithme. Une recherche linéaire est en O(n), tandis qu'une recherche dichotomique est en O(log n) sur un tableau trié. Les algorithmes de tri naïfs sont en O(n²) et les tris efficaces en O(n log n).
                        Les structures de données adaptent l'organisation en mémoire : tableau, liste chaînée, pile, file, arbre et table de hachage. Le choix d'une structure influence directement les performances.
                        """,
                        1
                ),
                new SeedCourse(
                        "Sécurité des applications web",
                        "Authentification, autorisation et défenses contre les attaques web courantes.",
                        """
                        La sécurité d'une application web commence par une authentification solide. Les mots de passe doivent être hachés avec un algorithme lent comme BCrypt. Les sessions ou les jetons signés permettent de maintenir l'identité de l'utilisateur.
                        L'autorisation vérifie les droits avant chaque action. Un contrôle côté serveur est indispensable, même si l'interface masque certaines fonctions. Les requêtes SQL doivent utiliser des paramètres pour éviter les injections.
                        Les attaques XSS injectent du script dans les pages et contournent la confiance du navigateur. La validation des entrées, l'échappement des sorties et une politique CSP réduisent ce risque. HTTPS protège les échanges en transit et les en-têtes de sécurité limitent plusieurs catégories d'attaques.
                        """,
                        2
                ),
                new SeedCourse(
                        "Architecture des microservices",
                        "Découpage en services, communication et résilience d'un système distribué.",
                        """
                        Une architecture microservices découpe une application en services autonomes, chacun responsable d'un domaine métier et de ses données. Une API gateway centralise l'accès, applique la sécurité et route les requêtes vers les services concernés.
                        La découverte de services permet aux instances de se trouver dynamiquement. Un serveur de configuration centralise les paramètres communs. Les services communiquent par REST, GraphQL, gRPC ou messagerie asynchrone selon le besoin.
                        La résilience repose sur les délais d'attente, les nouvelles tentatives contrôlées, les disjoncteurs et l'idempotence. L'observabilité combine journaux, métriques et traces distribuées. Un identifiant de corrélation facilite le diagnostic de bout en bout.
                        """,
                        2
                ),
                new SeedCourse(
                        "Systèmes d'exploitation",
                        "Processus, mémoire, ordonnancement et systèmes de fichiers.",
                        """
                        Un système d'exploitation gère les ressources matérielles et fournit des abstractions aux programmes. Un processus possède son propre espace mémoire, tandis que les threads d'un même processus partagent certaines ressources.
                        L'ordonnanceur décide quel processus ou thread s'exécute sur le processeur. Les algorithmes de planification cherchent à équilibrer temps de réponse, débit et équité. La mémoire virtuelle isole les processus et permet la pagination.
                        Le système de fichiers organise les données persistantes en fichiers et répertoires. Les appels système constituent l'interface entre les programmes et le noyau. La synchronisation protège les ressources partagées contre les accès concurrents.
                        """,
                        2
                ),
                new SeedCourse(
                        "Développement web front-end",
                        "HTML, CSS, JavaScript et applications Angular modernes.",
                        """
                        Le front-end construit l'interface utilisateur dans le navigateur. HTML décrit la structure, CSS définit la présentation et JavaScript ajoute l'interactivité. Le DOM représente la page sous forme d'arbre d'éléments.
                        Une application Angular organise l'interface en composants autonomes. Les templates déclarent la vue, les classes portent la logique et les services partagent les données. La liaison de données synchronise l'interface avec l'état de l'application.
                        Les applications modernes utilisent des routes, des formulaires validés et une gestion explicite des états de chargement et d'erreur. Les appels HTTP sont typés et centralisés. L'accessibilité et les performances complètent la qualité de l'expérience utilisateur.
                        """,
                        3
                ),
                new SeedCourse(
                        "Intelligence artificielle et apprentissage automatique",
                        "Apprentissage supervisé, modèles génératifs et grands modèles de langage.",
                        """
                        L'apprentissage automatique construit des modèles à partir de données. L'apprentissage supervisé associe des entrées à des étiquettes, tandis que l'apprentissage non supervisé recherche des structures sans étiquette.
                        Un réseau de neurones empile des couches de transformations. L'entraînement ajuste les poids pour minimiser une fonction de perte. La validation et la test permettent d'évaluer la capacité de généralisation et de détecter le surapprentissage.
                        Les grands modèles de langage prédisent des tokens à partir d'un contexte. Un prompt décrit la tâche attendue, mais la sortie doit être validée par un schéma strict. Les garde-fous, la limitation du contexte et la traçabilité sont essentiels pour une utilisation fiable.
                        """,
                        3
                ),
                new SeedCourse(
                        "Gestion de projet agile",
                        "Scrum, itérations, rôle de l'équipe et amélioration continue.",
                        """
                        Les méthodes agiles organisent le travail en itérations courtes afin de livrer de la valeur rapidement. Scrum définit des rôles comme le product owner, le scrum master et l'équipe de développement. Le backlog priorise les besoins du produit.
                        Un sprint commence par une planification et se termine par une revue et une rétrospective. Des réunions quotidiennes synchronisent l'équipe et révèlent les obstacles. Chaque itération produit un incrément potentiellement livrable.
                        La qualité repose sur des critères d'acceptation clairs, des tests réguliers et une définition commune du terminé. L'amélioration continue analyse les problèmes et ajuste les pratiques. La transparence et la collaboration réduisent les risques.
                        """,
                        3
                )
        );
    }

    private record SeedCourse(String title, String description, String body, int ownerIndex) {
    }
}
