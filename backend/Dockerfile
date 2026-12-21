# 构建阶段：Maven + JDK 21
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# 使用阿里云 Maven 镜像（国内服务器加速）
COPY settings.xml /root/.m2/settings.xml

COPY pom.xml ./
# 先预热依赖，命中缓存后后续构建更快；失败不中断（最终 package 会再次解析）
RUN mvn -B -q dependency:go-offline || true

COPY src ./src
RUN mvn -B -q -Dmaven.test.skip=true package

# 运行阶段
FROM eclipse-temurin:21-jre
WORKDIR /app
ENV TZ=Asia/Shanghai
COPY --from=build /app/target/*.jar app.jar
RUN mkdir -p /app/uploads
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
