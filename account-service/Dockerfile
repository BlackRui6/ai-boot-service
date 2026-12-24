# ---------- 阶段1：构建 ----------
FROM docker.m.daocloud.io/library/maven:3.9-eclipse-temurin-17-alpine AS builder
WORKDIR /build

# ② 写入阿里云 mirror（覆盖镜像自带的 settings.xml）
RUN printf '%s\n' \
  '<?xml version="1.0" encoding="UTF-8"?>' \
  '<settings><mirrors><mirror>' \
  '<id>aliyun</id><mirrorOf>central</mirrorOf>' \
  '<url>https://maven.aliyun.com/repository/public</url>' \
  '</mirror></mirrors></settings>' \
  > /usr/share/maven/conf/settings.xml

COPY pom.xml .
RUN mvn dependency:go-offline -B -Dmaven.repo.local=/build/.m2

COPY src ./src
# ① 关键：没有 -o！go-offline 漏的包由 package 自己联网补齐
RUN mvn package -DskipTests -B -Dmaven.repo.local=/build/.m2

# ---------- 阶段2：运行 ----------
FROM docker.m.daocloud.io/library/eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /build/target/*.jar app.jar
EXPOSE 8088
ENTRYPOINT ["java", "-jar", "app.jar"]
