package com.revisia.auth.seed;

import com.revisia.auth.entity.UserAccount;
import com.revisia.auth.entity.UserRole;
import com.revisia.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final String TEACHER_PASSWORD = "Teacher123!";
    private static final String STUDENT_PASSWORD = "Student123!";

    private static final String[][] TEACHERS = {
            {"Claire", "Martin"},
            {"Karim", "Benali"},
            {"Sophie", "Dubois"}
    };

    private static final String[][] STUDENTS = {
            {"Amine", "Bensalem"},
            {"Lina", "Haddad"},
            {"Youssef", "El Amrani"},
            {"Emma", "Petit"},
            {"Nathan", "Moreau"},
            {"Sofia", "Rossi"},
            {"Lucas", "Bernard"},
            {"Inès", "Lefebvre"},
            {"Adam", "Cohen"},
            {"Chloé", "Garcia"},
            {"Rayan", "Diallo"},
            {"Manon", "Roux"},
            {"Hugo", "Fournier"},
            {"Sarah", "Lambert"},
            {"Mehdi", "Bouzid"},
            {"Alice", "Mercier"},
            {"Tom", "Blanchard"},
            {"Nora", "Cherif"},
            {"Louis", "Gauthier"},
            {"Jade", "Perrin"},
            {"Ilyes", "Mansouri"},
            {"Camille", "Faure"},
            {"Noah", "Girard"},
            {"Zoé", "André"},
            {"Enzo", "Robin"},
            {"Léa", "Masson"},
            {"Gabriel", "Perez"},
            {"Maya", "Sanchez"},
            {"Théo", "Marchand"},
            {"Aya", "Benkirane"}
    };

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String teacherPasswordHash = passwordEncoder.encode(TEACHER_PASSWORD);
        String studentPasswordHash = passwordEncoder.encode(STUDENT_PASSWORD);
        int created = 0;

        for (int i = 0; i < TEACHERS.length; i++) {
            created += seedUser(
                    "teacher",
                    i + 1,
                    "teacher" + (i + 1) + "@revisia.local",
                    teacherPasswordHash,
                    TEACHERS[i][0],
                    TEACHERS[i][1],
                    UserRole.TEACHER
            );
        }

        for (int i = 0; i < STUDENTS.length; i++) {
            created += seedUser(
                    "student",
                    i + 1,
                    "student" + (i + 1) + "@revisia.local",
                    studentPasswordHash,
                    STUDENTS[i][0],
                    STUDENTS[i][1],
                    UserRole.STUDENT
            );
        }

        log.info("Auth seed completed: {} account(s) created", created);
    }

    private int seedUser(
            String entity,
            int index,
            String email,
            String passwordHash,
            String firstName,
            String lastName,
            UserRole role
    ) {
        if (users.existsByEmailIgnoreCase(email)) {
            return 0;
        }
        users.save(new UserAccount(
                SeedIds.id(entity, index),
                email,
                passwordHash,
                firstName,
                lastName,
                role,
                Instant.now()
        ));
        return 1;
    }
}
