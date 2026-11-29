FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
RUN mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy -Dartifact=com.h2database:h2:2.3.232 -DoutputDirectory=/build/lib
COPY DbServer.java .
RUN javac -cp lib/h2-2.3.232.jar DbServer.java
FROM eclipse-temurin:25-jre
WORKDIR /opt/h2
COPY --from=build /build/lib/h2-2.3.232.jar h2.jar
COPY --from=build /build/DbServer.class .
RUN mkdir -p /data && chown 10001:10001 /data
USER 10001:10001
EXPOSE 9092 8082
ENTRYPOINT ["java","-cp","/opt/h2/h2.jar:/opt/h2","DbServer"]