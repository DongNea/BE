# GitHub Actions가 테스트를 통과시킨 jar 파일을 이미지에 담음
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY build/libs/*-SNAPSHOT.jar app.jar
RUN adduser -S app
USER app
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
