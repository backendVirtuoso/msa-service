# 🚀 MSA 기반 게시판 시스템

> Spring Boot와 마이크로서비스 아키텍처를 활용한 게시판 및 포인트 시스템

## 📋 프로젝트 개요

이 프로젝트는 **마이크로서비스 아키텍처(MSA)**를 기반으로 구현된 게시판 시스템입니다. 
사용자 인증, 게시글 관리, 포인트 시스템을 독립적인 서비스로 분리하고, 
이벤트 기반 통신과 API Gateway를 통한 라우팅을 구현하여 확장 가능하고 유지보수가 용이한 구조를 설계했습니다.

## 🛠️ 기술 스택

### Backend
- **Java 21**
- **Spring Boot 3.5.6**
- **Spring Cloud Gateway** - API Gateway
- **Spring Data JPA** - ORM
- **Spring Kafka** - 이벤트 기반 메시징

### Database & Messaging
- **MySQL** - 각 서비스별 독립 DB
- **Apache Kafka** - 이벤트 스트리밍

### Security
- **JWT (JSON Web Token)** - 인증/인가

### Build Tool
- **Gradle**

## 🏗️ 시스템 아키텍처

```
┌─────────────────────────────────────────────────────────────┐
│                        Client                                │
└────────────────────┬────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────┐
│              API Gateway (Port: 8000)                        │
│  - JWT 인증 필터                                              │
│  - 라우팅 & 로드밸런싱                                         │
└──────┬──────────────┬──────────────┬───────────────────────┘
       │              │              │
       ▼              ▼              ▼
┌─────────────┐  ┌──────────────┐  ┌─────────────┐
│User Service │  │Board Service │  │Point Service│
│  Port:8080  │  │  Port:8081   │  │  Port:8082  │
│             │  │              │  │             │
│  user-db    │  │  board-db    │  │  point-db   │
│  (MySQL)    │  │  (MySQL)     │  │  (MySQL)    │
└─────┬───────┘  └───┬──────────┘  └─────────────┘
      │              │
      └──────┬───────┘
             ▼
    ┌─────────────────┐
    │  Apache Kafka   │
    │  - user.signed-up
    │  - board.created
    └─────────────────┘
```

## 🔥 핵심 기능

### 1️⃣ 사용자 서비스 (User Service)
- ✅ **회원가입** - 신규 회원 등록 및 가입 시 1000 포인트 자동 지급
- ✅ **로그인** - JWT 토큰 발급
- ✅ **활동 점수 관리** - 게시글 작성 시 활동 점수 10점 적립
- ✅ **Kafka Event 발행** - 회원가입 완료 이벤트 (`user.signed-up`)
- ✅ **Kafka Event 수신** - 게시글 작성 완료 이벤트 (`board.created`)

### 2️⃣ 게시판 서비스 (Board Service)
- ✅ **게시글 작성** - JWT 인증 필수, 작성 시 100 포인트 차감
- ✅ **게시글 조회** - 단건 조회 / 목록 조회
- ✅ **SAGA 패턴** - 분산 트랜잭션 보상 처리
  - 게시글 작성 실패 시 차감된 포인트 복구
  - 포인트 차감 실패 시 저장된 게시글 삭제
- ✅ **서비스 간 통신** - User Service, Point Service와 HTTP 통신
- ✅ **연관관계 활용** - User 정보를 Board에서 직접 참조 가능
- ✅ **Kafka Event 발행** - 게시글 작성 완료 이벤트 (`board.created`)
- ✅ **Kafka Event 수신** - 회원가입 완료 이벤트 수신 및 사용자 정보 동기화

### 3️⃣ 포인트 서비스 (Point Service)
- ✅ **포인트 적립** - 회원가입 보상, 이벤트 적립
- ✅ **포인트 차감** - 게시글 작성 시 차감
- ✅ **Internal API** - 타 서비스에서만 호출 가능한 내부 API

### 4️⃣ API Gateway
- ✅ **라우팅** - 각 마이크로서비스로 요청 전달
- ✅ **JWT 인증 필터** - 게시글 작성 API에 대한 토큰 검증
- ✅ **사용자 정보 전달** - JWT에서 추출한 userId를 `X-User-Id` 헤더로 전달

## 💡 주요 구현 패턴

### 🔸 SAGA 패턴 (보상 트랜잭션)
```java
// Board Service - 게시글 작성 시 분산 트랜잭션 처리
public void create(CreateBoardRequestDto dto, Long userId) {
    boolean isBoardCreated = false;
    boolean isPointDeducted = false;
    
    try {
        // 1. 포인트 차감
        pointClient.deductPoints(userId, 100);
        isPointDeducted = true;
        
        // 2. 게시글 저장
        Board board = boardRepository.save(new Board(...));
        isBoardCreated = true;
        
        // 3. 이벤트 발행
        kafkaTemplate.send("board.created", event);
        
    } catch (Exception e) {
        // 보상 트랜잭션 실행
        if (isBoardCreated) boardRepository.deleteById(boardId);
        if (isPointDeducted) pointClient.addPoints(userId, 100);
        throw e;
    }
}
```

### 🔸 이벤트 기반 통신 (Event-Driven)
- **회원가입 이벤트** → Board Service에서 사용자 정보 동기화
- **게시글 작성 이벤트** → User Service에서 활동 점수 적립

### 🔸 API Gateway 패턴
- 단일 진입점을 통한 모든 요청 관리
- JWT 기반 인증/인가 중앙화
- 마이크로서비스 라우팅

## 📡 API 엔드포인트

### User Service (Port: 8080)
```http
POST   /api/users/sign-up     # 회원가입
POST   /api/users/login        # 로그인 (JWT 발급)
GET    /internal/users/{id}    # 사용자 조회 (내부 API)
```

### Board Service (Port: 8081)
```http
POST   /api/boards             # 게시글 작성 (JWT 필수)
GET    /api/boards/{boardId}   # 게시글 상세 조회
GET    /api/boards             # 게시글 목록 조회
```

### Point Service (Port: 8082)
```http
POST   /internal/points/add    # 포인트 적립 (내부 API)
POST   /internal/points/deduct # 포인트 차감 (내부 API)
```

### API Gateway (Port: 8000)
```
/api/users/**      → User Service
/api/boards (POST) → Board Service (JWT 인증 적용)
/api/boards/**     → Board Service
```

## 🗄️ 데이터베이스 설계

### User Service DB (user-db)
```sql
users
- user_id (PK)
- email
- name
- password
- activity_score
```

### Board Service DB (board-db)
```sql
boards
- board_id (PK)
- title
- content
- user_id (FK)

users (복제 데이터)
- user_id (PK)
- name
```

### Point Service DB (point-db)
```sql
points
- point_id (PK)
- user_id
- amount
```

## 🚀 실행 방법

### 1. 사전 요구사항
```bash
- Java 21
- MySQL 8.0+
- Apache Kafka
- Gradle 8.x
```

### 2. MySQL 데이터베이스 생성
```sql
CREATE DATABASE user_db;
CREATE DATABASE board_db;
CREATE DATABASE point_db;
```

### 3. Kafka 실행
```bash
# Zookeeper 실행
bin/zookeeper-server-start.sh config/zookeeper.properties

# Kafka 실행
bin/kafka-server-start.sh config/server.properties
```

### 4. 각 서비스 실행
```bash
# User Service
cd user-service
./gradlew bootRun

# Board Service
cd board-service
./gradlew bootRun

# Point Service
cd point-service
./gradlew bootRun

# API Gateway
cd api-gateway-service
./gradlew bootRun
```

## 📌 포트 구성
| 서비스 | 포트 | Database 포트 |
|--------|------|---------------|
| API Gateway | 8000 | - |
| User Service | 8080 | 3306 |
| Board Service | 8081 | 3307 |
| Point Service | 8082 | 3308 |

## 🔐 JWT 인증 플로우

1. 사용자가 `/api/users/login` 호출 → JWT 토큰 발급
2. 게시글 작성 시 `Authorization` 헤더에 JWT 포함
3. API Gateway의 `JwtAuthenticationFilter`에서 토큰 검증
4. 검증 성공 시 `X-User-Id` 헤더에 userId 추가하여 Board Service로 전달
5. Board Service는 헤더에서 userId를 추출하여 사용

## 📊 주요 비즈니스 로직

### 회원가입 플로우
```
1. User Service에 회원가입 요청
2. 사용자 정보 DB 저장
3. Point Service 호출 → 1000 포인트 지급
4. Kafka 이벤트 발행 (user.signed-up)
5. Board Service가 이벤트 수신 → 사용자 정보 동기화
```

### 게시글 작성 플로우
```
1. API Gateway에서 JWT 검증
2. Board Service로 요청 전달
3. Point Service 호출 → 100 포인트 차감
4. 게시글 DB 저장
5. Kafka 이벤트 발행 (board.created)
6. User Service가 이벤트 수신 → 활동 점수 10점 적립
   * 주의: 활동 점수 적립은 10초 지연됨 (시뮬레이션)
```

## 🎯 프로젝트에서 다룬 기술 개념

- ✅ **마이크로서비스 아키텍처 (MSA)**
- ✅ **API Gateway 패턴**
- ✅ **이벤트 기반 아키텍처 (Event-Driven Architecture)**
- ✅ **SAGA 패턴 (Choreography-based)**
- ✅ **분산 트랜잭션 & 보상 트랜잭션**
- ✅ **서비스 간 통신 (동기: HTTP, 비동기: Kafka)**
- ✅ **JWT 기반 인증/인가**
- ✅ **Database per Service 패턴**
- ✅ **데이터 동기화 전략**

## 📝 참고사항

- JWT Secret: `aicode-secret-0812-1113-1234-1234`
- Kafka Bootstrap Server: `localhost:9092`
- 게시글 작성 시 활동 점수 적립은 **비동기 처리**되며 10초 지연됩니다
- Point Service와 내부 API는 `/internal` 경로를 사용하여 외부 노출을 방지합니다
- Board Service는 두 가지 조회 방식을 지원합니다:
  - `getBoard()` / `getBoards()`: 서비스 간 HTTP 통신
  - `getBoard2()` / `getBoards2()`: JPA 연관관계 활용

---

**개발자**: MSA 기반 시스템 설계 및 구현  
**목적**: 마이크로서비스 아키텍처 학습 및 분산 시스템 이해
