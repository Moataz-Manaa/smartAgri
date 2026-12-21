// Pipeline CI/CD de SmartAgri (projet ICA) : Jenkins sous Windows, déploiement sur Docker Desktop.
// Déclenché par un git push (webhook GitHub, via ngrok). Aucun secret ici : tout passe par les Credentials.
//   github-cred    : identifiant GitHub + Personal Access Token (checkout, configuré dans le job)
//   dockerhub-cred : identifiant Docker Hub + Access Token (Read & Write)
//   sonar-token    : token SonarQube (Secret text, utilisé par le serveur « sonarqube » de Jenkins)
//   smartagri-env  : fichier secret, contenu du .env de déploiement (mots de passe, secret Keycloak)
pipeline {
    agent any

    triggers {
        githubPush()
    }

    tools {
        jdk 'jdk21'
    }

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '15'))
    }

    environment {
        // Compte Docker Hub public : préfixe des images smartagri-backend, -frontend et -ml.
        DOCKERHUB_USER = 'A_RENSEIGNER'
        BACKEND = 'backend'
        // Le modèle ML n'est pas dans Git : il est lu sur le poste, en lecture seule.
        SMARTAGRI_MODELE_DIR = 'C:\\Developement\\smartAgri\\datasets\\modeles\\mobilenetv2-v1'
        // Connexion Docker Hub isolée dans le workspace : ne touche pas à celle de Docker Desktop.
        DOCKER_CONFIG = "${WORKSPACE}\\.docker-ci"
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                script {
                    // Tag immuable : hash court du commit construit. « latest » est ajouté au push.
                    env.TAG = env.GIT_COMMIT.take(7)
                    currentBuild.displayName = "#${env.BUILD_NUMBER} ${env.TAG}"
                }
            }
        }

        stage('Build') {
            steps {
                dir(env.BACKEND) {
                    bat 'mvnw.cmd -B clean compile'
                }
            }
        }

        stage('Tests unitaires') {
            steps {
                dir(env.BACKEND) {
                    // Surefire : classes *Tests, JUnit 5 et Mockito, sans contexte Spring.
                    bat 'mvnw.cmd -B test'
                }
            }
        }

        stage("Tests d'intégration") {
            steps {
                dir(env.BACKEND) {
                    // Failsafe : classes *IT, profil « test » sur H2. Rapport JaCoCo et seuil de 70 %.
                    bat 'mvnw.cmd -B verify -DskipUnitTests=true'
                }
            }
        }

        stage('Analyse SonarQube') {
            steps {
                dir(env.BACKEND) {
                    withSonarQubeEnv('sonarqube') {
                        bat 'mvnw.cmd -B org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar ' +
                            '-Dsonar.projectKey=smartagri -Dsonar.projectName=SmartAgri ' +
                            '-Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml'
                    }
                }
            }
        }

        stage('Quality Gate') {
            steps {
                // SonarQube prévient Jenkins par son webhook (/sonarqube-webhook/).
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('Package') {
            steps {
                dir(env.BACKEND) {
                    bat 'mvnw.cmd -B package -DskipTests -Djacoco.skip=true'
                }
                archiveArtifacts artifacts: 'backend/target/backend-*.jar', fingerprint: true
            }
        }

        stage('Build des images') {
            steps {
                // Docker Compose exige les variables du .env dès la lecture du fichier : copie temporaire,
                // supprimée à la fin du pipeline.
                withCredentials([file(credentialsId: 'smartagri-env', variable: 'ENV_FILE')]) {
                    bat 'copy /Y "%ENV_FILE%" .env > nul'
                }
                // Images multi-stage nommées DOCKERHUB_USER/smartagri-*:TAG (voir docker-compose.yml).
                bat 'docker compose build backend frontend ml'
            }
        }

        stage('Push Docker Hub') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-cred',
                        usernameVariable: 'DOCKERHUB_LOGIN', passwordVariable: 'DOCKERHUB_TOKEN')]) {
                    bat 'echo %DOCKERHUB_TOKEN%| docker login -u %DOCKERHUB_LOGIN% --password-stdin'
                }
                bat 'docker compose push backend frontend ml'
                bat '''
                    for %%s in (backend frontend ml) do (
                        docker tag %DOCKERHUB_USER%/smartagri-%%s:%TAG% %DOCKERHUB_USER%/smartagri-%%s:latest || exit /b 1
                        docker push %DOCKERHUB_USER%/smartagri-%%s:latest || exit /b 1
                    )
                '''
            }
            post {
                always {
                    bat 'docker logout'
                }
            }
        }

        stage('Déploiement') {
            steps {
                // Images tirées de Docker Hub, puis attente des healthchecks de tous les services.
                bat 'docker compose pull backend frontend ml'
                bat 'docker compose up -d --no-build --wait --wait-timeout 300'
                bat 'docker compose ps'
            }
        }

        stage('Tests fonctionnels') {
            steps {
                dir(env.BACKEND) {
                    // Comptes Keycloak temporaires : il faut l'administrateur du .env de déploiement.
                    bat '''
                        for /f "usebackq eol=# tokens=1,* delims==" %%a in ("..\\.env") do (
                            if "%%a"=="KC_BOOTSTRAP_ADMIN_USERNAME" set "KC_BOOTSTRAP_ADMIN_USERNAME=%%b"
                            if "%%a"=="KC_BOOTSTRAP_ADMIN_PASSWORD" set "KC_BOOTSTRAP_ADMIN_PASSWORD=%%b"
                        )
                        mvnw.cmd -B verify -Pfonctionnels
                    '''
                }
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults:
                'backend/target/surefire-reports/*.xml, backend/target/failsafe-reports/*.xml, backend/target/fonctionnels-reports/*.xml'
            recordCoverage(tools: [[parser: 'JACOCO', pattern: 'backend/target/site/jacoco/jacoco.xml']],
                    id: 'jacoco', name: 'Couverture JaCoCo', sourceCodeRetention: 'EVERY_BUILD')
            // Le .env et la connexion Docker Hub ne restent pas dans le workspace.
            bat 'if exist .env del /Q .env'
            bat 'if exist .docker-ci rmdir /S /Q .docker-ci'
        }
    }
}
