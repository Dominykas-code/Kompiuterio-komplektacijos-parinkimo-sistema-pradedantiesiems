FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src/ src/
RUN mkdir out && javac -encoding UTF-8 --add-modules jdk.httpserver -d out src/*.java

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out ./out
COPY web/ ./web/
ENV PCBUILDER_HOST=0.0.0.0 PCBUILDER_PORT=8081 PCBUILDER_DATA=/app/data
EXPOSE 8081
CMD ["java", "--add-modules", "jdk.httpserver", "-cp", "out", "Main", "--no-browser"]
