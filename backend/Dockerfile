# Backend Spring Boot : compilation avec Maven, puis exécution avec un JRE seul.
FROM maven:3.9-eclipse-temurin-21 AS construction
WORKDIR /construction
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
RUN groupadd --system smartagri && useradd --system --gid smartagri smartagri \
    && mkdir -p /donnees/photos-diagnostic && chown -R smartagri:smartagri /donnees
WORKDIR /application
COPY --from=construction /construction/target/backend-*.jar backend.jar
USER smartagri
ENV SMARTAGRI_DIAGNOSTIC_PHOTOS_DIR=/donnees/photos-diagnostic
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/application/backend.jar"]
