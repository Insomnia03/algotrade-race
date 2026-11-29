#!/bin/bash

echo "Starting Spring Boot Scaffolding..."

# 1. Auth Service
echo "Generating Auth Service..."
curl -s https://start.spring.io/starter.zip \
  -d dependencies=web,security,data-jpa,mysql,lombok \
  -d type=maven-project -d language=java -d bootVersion=3.2.4 \
  -d groupId=com.algotrade -d artifactId=auth-service -d name=auth-service \
  -d packageName=com.algotrade.auth -d javaVersion=17 \
  -o services/auth-service.zip
unzip -q -o services/auth-service.zip -d services/auth-service
rm services/auth-service.zip

# 2. API Gateway
echo "Generating API Gateway..."
curl -s https://start.spring.io/starter.zip \
  -d dependencies=gateway,web \
  -d type=maven-project -d language=java -d bootVersion=3.2.4 \
  -d groupId=com.algotrade -d artifactId=api-gateway -d name=api-gateway \
  -d packageName=com.algotrade.gateway -d javaVersion=17 \
  -o services/api-gateway.zip
unzip -q -o services/api-gateway.zip -d services/api-gateway
rm services/api-gateway.zip

# 3. Market Service
echo "Generating Market Service..."
curl -s https://start.spring.io/starter.zip \
  -d dependencies=web,data-jpa,mysql,lombok,webflux \
  -d type=maven-project -d language=java -d bootVersion=3.2.4 \
  -d groupId=com.algotrade -d artifactId=market-service -d name=market-service \
  -d packageName=com.algotrade.market -d javaVersion=17 \
  -o services/market-service.zip
unzip -q -o services/market-service.zip -d services/market-service
rm services/market-service.zip

# 4. Trading Service
echo "Generating Trading Service..."
curl -s https://start.spring.io/starter.zip \
  -d dependencies=web,data-jpa,mysql,lombok,webflux \
  -d type=maven-project -d language=java -d bootVersion=3.2.4 \
  -d groupId=com.algotrade -d artifactId=trading-service -d name=trading-service \
  -d packageName=com.algotrade.trading -d javaVersion=17 \
  -o services/trading-service.zip
unzip -q -o services/trading-service.zip -d services/trading-service
rm services/trading-service.zip

echo "✅ All 4 Microservices Generated Successfully!"