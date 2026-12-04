FROM eclipse-temurin:21-jdk AS build

WORKDIR /app
COPY src/main/java/ src/main/java/
RUN mkdir -p /app/classes \
    && find src/main/java -name '*.java' -print0 \
       | xargs -0 javac -encoding UTF-8 -d /app/classes

FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /app/classes/ /app/classes/

RUN mkdir -p /data \
    && touch /data/.volume-init \
    && chown -R 10001:10001 /data
USER 10001:10001

VOLUME ["/data"]
EXPOSE 8080 8081

ENTRYPOINT ["java", "-cp", "/app/classes", "de.tierschutzvereinpangea.dogbreeds.DogBreedsControler", "--data-dir", "/data", "--port", "8080", "--rest-port", "8081"]
