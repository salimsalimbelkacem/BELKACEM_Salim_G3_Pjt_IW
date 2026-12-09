package com.revisia.quiz.seed;

import com.revisia.quiz.entity.Answer;
import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.Question;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizStatus;
import com.revisia.quiz.repository.QuestionRepository;
import com.revisia.quiz.repository.QuizRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class QuizSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(QuizSeeder.class);

    private final QuizRepository quizzes;
    private final QuestionRepository questions;

    public QuizSeeder(QuizRepository quizzes, QuestionRepository questions) {
        this.quizzes = quizzes;
        this.questions = questions;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (quizzes.count() > 0) {
            log.info("Quiz seed skipped: quizzes already exist");
            return;
        }
        Instant now = Instant.now();
        List<SeedQuiz> seeds = seedQuizzes();
        int createdQuizzes = 0;
        int createdQuestions = 0;

        for (int quizIndex = 0; quizIndex < seeds.size(); quizIndex++) {
            SeedQuiz seed = seeds.get(quizIndex);
            int number = quizIndex + 1;
            UUID quizId = SeedIds.id("quiz", number);
            Instant createdAt = now.minus(Duration.ofDays(45L - quizIndex * 3L));
            Instant publishedAt = seed.status() == QuizStatus.PUBLISHED
                    ? createdAt.plus(Duration.ofDays(1))
                    : null;
            Quiz quiz = new Quiz(
                    quizId,
                    SeedIds.id("course", number),
                    SeedIds.id("teacher", seed.ownerIndex()),
                    seed.title(),
                    seed.description(),
                    seed.difficulty(),
                    seed.status(),
                    seed.questions().size(),
                    createdAt,
                    createdAt,
                    publishedAt
            );
            quizzes.save(quiz);

            List<Question> quizQuestions = new ArrayList<>();
            for (int questionIndex = 0; questionIndex < seed.questions().size(); questionIndex++) {
                SeedQuestion seedQuestion = seed.questions().get(questionIndex);
                Question question = new Question(
                        SeedIds.id("quiz-question", quizIndex + ":" + questionIndex),
                        quiz,
                        seedQuestion.prompt(),
                        "Réponse attendue : " + seedQuestion.correct(),
                        questionIndex,
                        createdAt.plus(Duration.ofMinutes(questionIndex + 1L)),
                        createdAt.plus(Duration.ofMinutes(questionIndex + 1L))
                );
                List<String> options = new ArrayList<>(seedQuestion.wrong());
                int correctPosition = (quizIndex + questionIndex) % 4;
                options.add(correctPosition, seedQuestion.correct());
                for (int answerIndex = 0; answerIndex < options.size(); answerIndex++) {
                    question.addAnswer(new Answer(
                            SeedIds.id("quiz-answer", quizIndex + ":" + questionIndex + ":" + answerIndex),
                            question,
                            options.get(answerIndex),
                            answerIndex == correctPosition,
                            answerIndex
                    ));
                }
                quizQuestions.add(question);
            }
            questions.saveAll(quizQuestions);
            createdQuizzes++;
            createdQuestions += quizQuestions.size();
        }
        log.info("Quiz seed completed: {} quiz(zes) and {} question(s) created", createdQuizzes, createdQuestions);
    }

    private List<SeedQuiz> seedQuizzes() {
        return List.of(
                new SeedQuiz(
                        "Réseaux informatiques - Fondamentaux",
                        "Validez les bases du modèle OSI et de la pile TCP/IP.",
                        Difficulty.EASY,
                        QuizStatus.PUBLISHED,
                        1,
                        List.of(
                                q("Combien de couches contient le modèle OSI ?", "7", "3", "4", "5"),
                                q("Quel protocole assure une transmission fiable et ordonnée ?", "TCP", "UDP", "ICMP", "ARP"),
                                q("Quel est le rôle principal du DNS ?", "Traduire les noms de domaine en adresses IP", "Chiffrer les échanges web", "Attribuer les adresses MAC", "Router les paquets entre réseaux"),
                                q("Quel protocole est utilisé par les navigateurs pour charger une page web ?", "HTTP", "FTP", "SMTP", "SSH"),
                                q("Quelle couche du modèle OSI est la plus basse ?", "La couche physique", "La couche transport", "La couche application", "La couche réseau")
                        )
                ),
                new SeedQuiz(
                        "Bases de données - Modélisation et SQL",
                        "Vérifiez les notions de clés, de normalisation et de transactions.",
                        Difficulty.MEDIUM,
                        QuizStatus.PUBLISHED,
                        1,
                        List.of(
                                q("Quel est le rôle d'une clé primaire ?", "Identifier de manière unique chaque ligne", "Relier deux bases de données", "Trier automatiquement les colonnes", "Chiffrer les données sensibles"),
                                q("Quelle commande SQL permet d'interroger des données ?", "SELECT", "INSERT", "DROP", "ALTER"),
                                q("Que garantit la propriété ACID ?", "Des transactions fiables", "La suppression des index", "La duplication des tables", "Le chiffrement des colonnes"),
                                q("À quoi sert une clé étrangère ?", "Référencer une ligne d'une autre table", "Créer un index unique", "Stocker un mot de passe", "Compter les lignes d'une table"),
                                q("Quel est l'objectif de la normalisation ?", "Réduire la redondance et les anomalies", "Augmenter le nombre de colonnes", "Supprimer toutes les relations", "Désactiver les transactions")
                        )
                ),
                new SeedQuiz(
                        "Java - Programmation orientée objet",
                        "Contrôlez les concepts d'encapsulation, d'héritage et de polymorphisme.",
                        Difficulty.HARD,
                        QuizStatus.PUBLISHED,
                        1,
                        List.of(
                                q("Qu'est-ce qu'un objet en programmation orientée objet ?", "Une instance de classe", "Un fichier source", "Une interface graphique", "Un type primitif"),
                                q("Que protège l'encapsulation ?", "L'état interne d'un objet", "La connexion réseau", "La mémoire du disque", "Le routeur"),
                                q("Quel est le but de l'héritage ?", "Spécialiser une classe existante", "Supprimer les méthodes", "Créer un serveur web", "Compresser les fichiers"),
                                q("Que permet le polymorphisme ?", "Utiliser une même référence pour plusieurs types concrets", "Compiler plusieurs projets", "Créer plusieurs bases de données", "Chiffrer des objets"),
                                q("Qu'est-ce qu'une interface en Java ?", "Un contrat que les classes implémentent", "Une classe finale", "Un format de fichier", "Un gestionnaire de threads")
                        )
                ),
                new SeedQuiz(
                        "Algorithmique - Complexité",
                        "Mesurez votre compréhension des structures de données et du Big O.",
                        Difficulty.EASY,
                        QuizStatus.DRAFT,
                        1,
                        List.of(
                                q("Quelle est la complexité d'une recherche dichotomique ?", "O(log n)", "O(n)", "O(n²)", "O(1)"),
                                q("Quelle complexité caractérise les tris efficaces ?", "O(n log n)", "O(n²)", "O(log n)", "O(n³)"),
                                q("Quelle est la complexité d'une recherche linéaire ?", "O(n)", "O(log n)", "O(1)", "O(n log n)"),
                                q("Quel principe suit une pile ?", "LIFO", "FIFO", "FIFO circulaire", "Aléatoire"),
                                q("Quel principe suit une file ?", "FIFO", "LIFO", "LIFO circulaire", "Aléatoire")
                        )
                ),
                new SeedQuiz(
                        "Sécurité web - Pratiques essentielles",
                        "Testez les réflexes de sécurité indispensables aux applications web.",
                        Difficulty.EASY,
                        QuizStatus.PUBLISHED,
                        2,
                        List.of(
                                q("Quel algorithme est adapté au hachage des mots de passe ?", "BCrypt", "MD5", "Base64", "ROT13"),
                                q("Comment prévenir une injection SQL ?", "Utiliser des requêtes paramétrées", "Concaténer les entrées utilisateur", "Désactiver HTTPS", "Stocker les requêtes en clair"),
                                q("Que cible une attaque XSS ?", "Injecter du script dans une page", "Saturer le disque", "Modifier le DNS", "Couper le routeur"),
                                q("Quel avantage principal apporte HTTPS ?", "Protéger les échanges en transit", "Supprimer les mots de passe", "Accélérer le serveur", "Remplacer l'authentification"),
                                q("Quand faut-il vérifier les autorisations ?", "Avant chaque action sensible", "Uniquement dans le navigateur", "Seulement à l'inscription", "Jamais côté serveur")
                        )
                ),
                new SeedQuiz(
                        "Microservices - Architecture",
                        "Évaluez vos connaissances sur les services distribués et leur résilience.",
                        Difficulty.MEDIUM,
                        QuizStatus.PUBLISHED,
                        2,
                        List.of(
                                q("Quel principe caractérise les microservices ?", "Des services autonomes faiblement couplés", "Une seule base de données partagée", "Un unique processus monolithique", "Une absence de communication réseau"),
                                q("À quoi sert la découverte de services ?", "Localiser les instances disponibles", "Chiffrer les messages", "Trier les journaux", "Compresser les images"),
                                q("Quel est le rôle d'une API Gateway ?", "Fournir un point d'entrée unique", "Stocker les fichiers PDF", "Exécuter les tests unitaires", "Créer les bases de données"),
                                q("Que vise la résilience d'un système distribué ?", "Tolérer les pannes partielles", "Supprimer tous les services", "Éviter les sauvegardes", "Centraliser les erreurs"),
                                q("Quel mécanisme favorise une communication asynchrone ?", "Un broker de messages", "Un appel HTTP bloquant", "Une boucle infinie", "Un fichier CSV")
                        )
                ),
                new SeedQuiz(
                        "Systèmes d'exploitation - Concepts",
                        "Révisez les processus, la mémoire et les systèmes de fichiers.",
                        Difficulty.HARD,
                        QuizStatus.DRAFT,
                        2,
                        List.of(
                                q("Qu'est-ce qu'un processus ?", "Un programme en cours d'exécution", "Un fichier texte", "Une adresse IP", "Un protocole réseau"),
                                q("Quel est le rôle de l'ordonnanceur ?", "Choisir le processus à exécuter", "Formater le disque", "Créer un compte utilisateur", "Router les paquets"),
                                q("Quelle abstraction offre la mémoire virtuelle ?", "Un espace mémoire indépendant du matériel", "Un stockage réseau", "Un chiffrement automatique", "Une base de données"),
                                q("À quoi sert un système de fichiers ?", "Organiser les données persistantes", "Accélérer le processeur", "Configurer le DNS", "Gérer les sessions web"),
                                q("Qu'est-ce qu'un interblocage ?", "Des processus qui s'attendent circulairement", "Un processus trop rapide", "Un disque plein", "Une erreur de syntaxe")
                        )
                ),
                new SeedQuiz(
                        "Front-end - Angular moderne",
                        "Testez les bases du web et des applications Angular standalone.",
                        Difficulty.EASY,
                        QuizStatus.PUBLISHED,
                        3,
                        List.of(
                                q("Quel langage décrit la structure d'une page web ?", "HTML", "CSS", "SQL", "Java"),
                                q("Quel langage contrôle la mise en forme d'une page web ?", "CSS", "HTML", "Python", "Bash"),
                                q("Sur quel langage repose principalement Angular ?", "TypeScript", "PHP", "Ruby", "C"),
                                q("Quel avantage offre un composant standalone ?", "Il peut être utilisé sans NgModule", "Il remplace le serveur", "Il supprime le HTML", "Il désactive les tests"),
                                q("À quoi sert un signal Angular ?", "Gérer un état réactif", "Compiler le CSS", "Créer une base de données", "Configurer le DNS")
                        )
                ),
                new SeedQuiz(
                        "IA - Apprentissage automatique",
                        "Contrôlez les notions d'apprentissage supervisé et de modèles génératifs.",
                        Difficulty.MEDIUM,
                        QuizStatus.PUBLISHED,
                        3,
                        List.of(
                                q("Que nécessite l'apprentissage supervisé ?", "Des données étiquetées", "Aucune donnée", "Uniquement des images", "Un serveur DNS"),
                                q("Que produit un modèle génératif ?", "Du contenu nouveau", "Uniquement des tableaux", "Des adresses IP", "Des fichiers PDF"),
                                q("Que fait un grand modèle de langage ?", "Prédire des tokens", "Router des paquets", "Compiler du CSS", "Gérer des transactions SQL"),
                                q("Que révèle le surapprentissage ?", "Une mémorisation excessive des données d'entraînement", "Une meilleure généralisation", "Un manque de données", "Un réseau plus rapide"),
                                q("À quoi sert un jeu de test ?", "Évaluer la généralisation du modèle", "Entraîner le modèle", "Déployer le modèle", "Nettoyer les données")
                        )
                ),
                new SeedQuiz(
                        "Gestion de projet - Agile",
                        "Validez les rituels et responsabilités de Scrum.",
                        Difficulty.HARD,
                        QuizStatus.DRAFT,
                        3,
                        List.of(
                                q("Comment appelle-t-on les itérations de Scrum ?", "Des sprints", "Des releases", "Des commits", "Des tickets"),
                                q("Quel est le rôle du Product Owner ?", "Prioriser le backlog produit", "Développer toutes les fonctionnalités", "Administrer les serveurs", "Tester uniquement l'interface"),
                                q("Quel est le rôle du Scrum Master ?", "Faciliter le processus Scrum", "Décider seule du contenu du produit", "Compter le chiffre d'affaires", "Gérer la base de données"),
                                q("Quel rituel favorise l'amélioration continue ?", "La rétrospective", "La réunion commerciale", "Le déploiement manuel", "La revue de code annuelle"),
                                q("Qu'est-ce que le backlog produit ?", "Une liste de besoins priorisés", "Un serveur de production", "Un diagramme réseau", "Un compte utilisateur")
                        )
                )
        );
    }

    private static SeedQuestion q(String prompt, String correct, String wrong1, String wrong2, String wrong3) {
        return new SeedQuestion(prompt, correct, List.of(wrong1, wrong2, wrong3));
    }

    private record SeedQuiz(
            String title,
            String description,
            Difficulty difficulty,
            QuizStatus status,
            int ownerIndex,
            List<SeedQuestion> questions
    ) {
    }

    private record SeedQuestion(String prompt, String correct, List<String> wrong) {
    }
}
