# ERP AI Assistant

> **AI Agent + RAG hỗ trợ nhập liệu và rà soát dữ liệu trong hệ thống ERP kế toán**
> Đồ án môn **Dự án công nghệ** — Trường Đại học Công nghệ, ĐHQG Hà Nội

---

## 1. Giới thiệu

Trong các hệ thống ERP kế toán, sai sót khi nhập liệu (sai thuế suất, lệch tổng tiền, nhập trùng hóa đơn, định khoản sai tài khoản…) thường chỉ được phát hiện khi đối chiếu cuối kỳ, gây tốn thời gian và rủi ro về thuế. **ERP AI Assistant** giải quyết bài toán này bằng cách kết hợp ba thành phần:

| Thành phần | Vai trò |
|---|---|
| **Rule Engine** | Phát hiện sai lệch một cách **tất định**, có thể kiểm chứng (Nợ ≠ Có, tiền thuế sai, hóa đơn trùng…) |
| **RAG** (Retrieval-Augmented Generation) | Truy xuất văn bản pháp luật, chế độ kế toán, tài liệu hướng dẫn để **giải thích** lỗi kèm trích dẫn nguồn |
| **AI Agent** | **Điều phối** các chức năng: trích xuất chứng từ, chạy rule, tra cứu tri thức, sinh đề xuất sửa |

### Nguyên tắc thiết kế cốt lõi

1. **Rule quyết định đúng/sai — LLM chỉ giải thích và đề xuất.**
2. **CSDL ERP chỉ đọc (read-only).** Mọi thay đổi chỉ là *đề xuất*, phải được con người duyệt.
3. **Mọi câu trả lời có trích dẫn nguồn**; không đủ căn cứ thì nói rõ.
4. **Dữ liệu nhạy cảm không rời hệ thống**: LLM mặc định chạy local (Ollama); khi dùng LLM cloud thì bắt buộc che (mask) dữ liệu.
5. **Mọi hành động đều được ghi nhật ký (audit log).**

---

## 2. Chức năng chính

### 2.1. Hỗ trợ nhập liệu
- Nhập từ **hóa đơn điện tử XML** (đọc tất định), **ảnh/PDF** (LLM vision) hoặc **mô tả bằng lời** (LLM). Các nguồn dùng LLM chỉ chạy với LLM local (`AI_PROVIDER=ollama`).
- Tự điền form chứng từ, gợi ý **định khoản Nợ/Có** (AI chọn tài khoản trong danh mục của công ty), hiển thị độ tin cậy từng trường và đánh dấu trường cần kiểm tra.
- Kiểm tra rule ngay khi nhập (gồm **trùng hóa đơn** so với ERP), xuất nháp ra JSON/Excel.

### 2.2. Rà soát & phát hiện sai lệch
- Rà soát **tức thời** từng chứng từ và rà soát **hàng loạt** theo kỳ (chạy nền qua RabbitMQ).
- 5 nhóm rule: trường dữ liệu (`FLD`), nội chứng từ (`DOC`), liên chứng từ (`XDOC`), quy định (`REG`), bất thường (`ANM`); áp dụng cho hóa đơn mua hàng, hóa đơn bán hàng và phiếu chi. Danh sách rule: `docs/architecture.md` §13.2.
- Phân loại mức độ: `ERROR` / `WARNING` / `INFO`.

### 2.3. Giải thích & đề xuất xử lý
- Giải thích lỗi bằng ngôn ngữ tự nhiên, **trích dẫn Điều/Khoản** văn bản.
- Đề xuất giá trị đúng hoặc bút toán điều chỉnh; đề xuất được **kiểm chứng lại bằng rule** trước khi hiển thị.

### 2.4. Duyệt đề xuất
- So sánh **trước/sau**, Chấp nhận / Từ chối kèm lý do, phân quyền theo vai trò.
- Đề xuất đã duyệt được xuất thành **phiếu đề nghị điều chỉnh** (CSV, Excel, PDF; không tự ghi vào ERP).

### 2.5. Trợ lý hỏi đáp nghiệp vụ
- Hỏi đáp về quy định, cách dùng phần mềm, và dữ liệu ("Tháng 10 có bao nhiêu hóa đơn chưa thanh toán?").
- Trả lời dạng stream, kèm trích dẫn.

### 2.6. Quản trị
- Quản lý rule (bật/tắt, chỉnh ngưỡng), kho tri thức (tải văn bản, hiệu lực), dashboard thống kê, xem audit log.

---

## 3. Kiến trúc tổng quan

```mermaid
flowchart TB
    subgraph FE["Frontend — Angular"]
        UI1[Nhập liệu]
        UI2[Rà soát]
        UI3[Duyệt đề xuất]
        UI4[Trợ lý chat]
        UI5[Quản trị]
    end

    subgraph BE["Backend — Spring Boot 3 + Spring AI (modular monolith)"]
        AG[agent<br/>Điều phối + tool calling]
        EN[entry<br/>Trích xuất chứng từ]
        RU[rule<br/>Rule engine]
        KN[knowledge<br/>RAG]
        RV[review<br/>Proposal & duyệt]
        ERP[erp<br/>Adapter read-only]
        AU[audit]
    end

    subgraph INFRA["Hạ tầng"]
        SQL[(SQL Server<br/>DB test công ty<br/>READ-ONLY)]
        PG[(PostgreSQL 16<br/>+ pgvector)]
        OL[Ollama<br/>LLM + BGE-M3]
        TEI[TEI<br/>bge-reranker-v2-m3]
        MQ[RabbitMQ]
    end

    FE -- REST / SSE --> BE
    AG --> EN & RU & KN & RV
    EN --> RU
    RU --> ERP
    AG --> ERP
    ERP --> SQL
    RU & RV & KN & AU --> PG
    AG & EN & KN --> OL
    KN --> TEI
    RU <--> MQ
```

Chi tiết: xem [`docs/architecture.md`](docs/architecture.md). API: xem [`docs/api-spec.md`](docs/api-spec.md).

---

## 4. Công nghệ sử dụng

| Lớp | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 3.x, Spring AI 1.x, Spring Security (JWT), Spring Data JPA, JdbcTemplate |
| Rule engine | Rule YAML + SpEL / SQL |
| AI | Ollama (LLM Qwen, embedding **BGE-M3**), HuggingFace TEI (**bge-reranker-v2-m3**) |
| CSDL | SQL Server (ERP, chỉ đọc), PostgreSQL 16 + pgvector (ứng dụng), Liquibase |
| Messaging | RabbitMQ |
| Frontend | Angular (standalone components), Angular Material |
| Test | JUnit 5, Mockito, AssertJ, Testcontainers, ArchUnit |
| Vận hành | Docker Compose, Spring Boot Actuator, Langfuse (tùy chọn) |

---

## 5. Cấu trúc repository

```
erp-ai-assistant/
├── README.md               # File này
├── CLAUDE.md               # Quy chuẩn cho AI agent / developer
├── .env.example            # Mẫu biến môi trường
├── docker-compose.yml      # Hạ tầng local
├── docs/                   # architecture.md, api-spec.md, adr/, báo cáo
├── knowledge/              # Tài liệu nguồn cho RAG (+ *.meta.yml)
├── eval/                   # Bộ dữ liệu & kết quả đánh giá
├── backend/                # Spring Boot (Maven)
└── frontend/               # Angular
```

Chi tiết cấu trúc thư mục: xem [`CLAUDE.md`](CLAUDE.md#3-cấu-trúc-thư-mục).

---

## 6. Hướng dẫn cài đặt (Setup Guide)

### 6.0. Chạy thử nhanh ở chế độ DEMO (không cần ERP thật)

```bash
ollama pull qwen2.5:7b && ollama pull bge-m3   # một lần (Ollama cài trên máy)
scripts/run-local.sh                           # Postgres + RabbitMQ + backend (dev,demo,ingest) + frontend
scripts/stop-local.sh                          # dừng, giữ dữ liệu
```

- Giao diện http://127.0.0.1:4200 · tài khoản `accountant/accountant@123`, `chief/chief@123`, `admin/admin@123`.
- **ERP giả lập** (`DemoErpQueryService`, profile `demo`): ~230 chứng từ TỔNG HỢP của 8 loại trong 90 ngày gần nhất,
  khoảng 1/4 có lỗi cài sẵn (MST sai, thiếu số chứng từ, ngày tương lai, tài khoản tổng hợp, tài khoản ngoài danh mục,
  hóa đơn trùng, đơn giá bất thường). Không phải dữ liệu công ty.
- **Tri thức mẫu** `knowledge-demo/` (tự soạn, KHÔNG phải văn bản pháp luật) được nạp tự động.
- **Không cần reranker**: chế độ demo xếp hạng bằng độ tương đồng vector (chất lượng thấp hơn; môi trường thật bắt buộc reranker).
- **Reranker thật (tùy chọn)**: `WITH_RERANKER=1 scripts/run-local.sh` (image TEI `cpu-1.8`, tải model ~2,3GB lần đầu, cần ~3GB RAM). Trên bộ 11 câu mẫu: điểm câu có đáp án 0,82–0,999, câu ngoài kho 0,000–0,002 (tách bạch hơn chế độ mặc định), nhưng truy xuất mất ~8 giây thay vì ~0,1 giây. Image `cpu-1.5` cũ lỗi `relative URL without a base` khi tải model.
- **Cổng bận** (ví dụ 8080 đang do dự án khác dùng): `BACKEND_PORT=8090 FRONTEND_PORT=4290 scripts/run-local.sh`.
- **Lưu ý cấu hình máy**: mô hình 7B chạy trên CPU cần khoảng 16 GB RAM; giải thích vi phạm và hỏi đáp mất từ 1 đến vài phút. Đọc hóa đơn từ ảnh (`qwen2.5vl:7b`) có thể quá thời gian chờ hoặc làm Ollama hết bộ nhớ trên máy không có GPU; nhập liệu bằng XML ổn định hơn. Kiểm chứng chức năng AI mới thực hiện khi chạy trực tiếp trên máy, chưa thực hiện trong container Docker.
- Đánh giá chất lượng: `scripts/run-eval.sh` (cần `run-local.sh` đang chạy) → báo cáo trong `eval/reports/`.
- LLM chạy CPU nên chậm: một lần giải thích vi phạm mất khoảng 1–2 phút (đã nâng timeout lên 5 phút trong `application-demo.yml`).
- Nếu cổng 5672 đã bị dịch vụ khác dùng, script tự chuyển RabbitMQ của dự án sang 5673. Log: `.run/backend.log`, `.run/frontend.log`.


### 6.1. Yêu cầu hệ thống

| Thành phần | Phiên bản / Yêu cầu |
|---|---|
| OS | Ubuntu 22.04+ (khuyến nghị), macOS, Windows + WSL2 |
| JDK | **21** (Temurin hoặc tương đương) |
| Maven | Dùng Maven Wrapper `./mvnw` có sẵn trong repo |
| Node.js | **20 LTS** trở lên, npm 10+ |
| Docker | Docker Engine 24+ và Docker Compose v2 |
| RAM | Tối thiểu **16 GB** (Ollama với model 7B chiếm ~6–8 GB) |
| GPU | Không bắt buộc; có GPU NVIDIA thì LLM nhanh hơn đáng kể |
| Mạng | Truy cập được tới **SQL Server DB test của công ty** (VPN nếu cần) |

### 6.2. Clone & cấu hình biến môi trường

```bash
git clone <repo-url> erp-ai-assistant
cd erp-ai-assistant
cp .env.example .env
```

Mở `.env` và điền các giá trị:

```dotenv
# ===== ERP (SQL Server – DB test công ty, CHỈ ĐỌC) =====
ERP_DB_URL=jdbc:sqlserver://<host>:1433;databaseName=<db>;encrypt=true;trustServerCertificate=true
ERP_DB_USER=<tai_khoan_read_only>
ERP_DB_PASSWORD=<mat_khau>
ERP_DEFAULT_COMPANY_ID=<company-id-dung-de-demo>

# ===== DB ứng dụng (PostgreSQL + pgvector) =====
APP_DB_HOST=localhost
APP_DB_PORT=5432
APP_DB_NAME=erpai
APP_DB_USER=erpai
APP_DB_PASSWORD=erpai_dev

# ===== AI =====
AI_PROVIDER=ollama                      # ollama | openai | anthropic
OLLAMA_BASE_URL=http://localhost:11434
AI_CHAT_MODEL=qwen2.5:7b
AI_EMBEDDING_MODEL=bge-m3
AI_VISION_MODEL=qwen2.5vl:7b          # nhập liệu từ ảnh/PDF scan (chỉ với LLM local)
AI_EMBEDDING_DIMENSIONS=1024
RERANKER_BASE_URL=http://localhost:8081
# Chỉ cần khi AI_PROVIDER khác ollama (dữ liệu sẽ được mask trước khi gửi)
AI_API_KEY=

# ===== RabbitMQ =====
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USER=erpai
RABBITMQ_PASSWORD=erpai_dev

# ===== Bảo mật =====
JWT_SECRET=<chuoi-ngau-nhien-toi-thieu-64-ky-tu>
JWT_ACCESS_TTL_MINUTES=60
```

> ⚠️ **Tuyệt đối không commit file `.env`** và không dùng tài khoản SQL Server có quyền ghi.
> Nên đề nghị DBA cấp một user chỉ có quyền `db_datareader` trên DB test.

### 6.3. Khởi động hạ tầng

```bash
docker compose up -d
docker compose ps        # Đảm bảo tất cả service ở trạng thái healthy
```

| Service | Image | Cổng | Mục đích |
|---|---|---|---|
| `postgres` | `pgvector/pgvector:pg16` | 5432 | DB ứng dụng + vector store |
| `ollama` | `ollama/ollama` | 11434 | LLM chat + embedding |
| `reranker` | `ghcr.io/huggingface/text-embeddings-inference` (CPU) | 8081 | Rerank kết quả truy xuất |
| `rabbitmq` | `rabbitmq:3-management` | 5672 / 15672 | Hàng đợi rà soát hàng loạt |
| `langfuse` *(profile `observability`)* | `langfuse/langfuse` | 3000 | Trace LLM (tùy chọn) |

Tải model cho Ollama (lần đầu, ~5 GB):

```bash
docker compose exec ollama ollama pull qwen2.5:7b
docker compose exec ollama ollama pull bge-m3
docker compose exec ollama ollama pull qwen2.5vl:7b   # chỉ cần nếu dùng nhập liệu từ ảnh/PDF scan
docker compose exec ollama ollama list
```

### 6.4. Chạy backend

```bash
cd backend
./mvnw clean verify                                    # Build + test
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev  # Chạy ở http://localhost:8080
```

Khi khởi động, ứng dụng sẽ:
1. Chạy Liquibase migration **chỉ trên PostgreSQL**.
2. Kiểm tra kết nối SQL Server (chỉ `SELECT 1`) — lỗi kết nối sẽ được log rõ ràng.
3. Nạp rule từ `src/main/resources/rules/**/*.yml` vào bảng `rule_definition`.
4. Tạo tài khoản mặc định cho môi trường `dev` (xem mục 6.7).

Kiểm tra sức khỏe:

```bash
curl http://localhost:8080/actuator/health
# {"status":"UP","components":{"appDb":{"status":"UP"},"erpDb":{"status":"UP"},"ollama":{"status":"UP"}, ...}}
```

### 6.5. Nạp kho tri thức (RAG)

Đặt tài liệu vào `knowledge/` theo quy ước trong `CLAUDE.md`, mỗi file kèm một `*.meta.yml`:

```yaml
# knowledge/circular/tt-xx-yyyy-btc_che-do-ke-toan.meta.yml
title: "Thông tư hướng dẫn chế độ kế toán doanh nghiệp"
docNumber: "XX/YYYY/TT-BTC"
docType: CIRCULAR
issuedDate: 2025-01-01
effectiveFrom: 2025-01-01
effectiveTo: null
supersededBy: null
sourceUrl: "https://..."
```

Chạy ingestion:

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,ingest
```

Hoặc tải lên qua giao diện **Quản trị → Kho tri thức** / API `POST /api/v1/knowledge/documents`.

### 6.6. Chạy frontend

```bash
cd frontend
npm ci
npm start            # http://localhost:4200, proxy /api → http://localhost:8080
```

### 6.7. Tài khoản mặc định (chỉ profile `dev`)

| Username | Mật khẩu | Vai trò |
|---|---|---|
| `accountant` | `accountant@123` | `ACCOUNTANT` — kế toán viên |
| `chief` | `chief@123` | `CHIEF_ACCOUNTANT` — kế toán trưởng, duyệt đề xuất |
| `admin` | `admin@123` | `ADMIN` — quản trị rule, kho tri thức |

### 6.8. Chạy toàn bộ bằng Docker

Mặc định chạy **chế độ DEMO** (ERP giả lập, tài liệu mẫu). Không cần file `.env`.

```bash
# A. Máy chưa cài Ollama: dùng container Ollama (tải image ~8GB và model ~6GB ở lần đầu)
export OLLAMA_BASE_URL=http://ollama:11434
docker compose --profile app --profile ollama up -d --build
docker compose exec ollama ollama pull qwen2.5:7b
docker compose exec ollama ollama pull bge-m3
docker compose restart backend        # nạp tài liệu mẫu sau khi đã có model

# B. Máy đã cài Ollama: container gọi Ollama qua host.docker.internal
#    Trên Linux, Ollama mặc định chỉ nghe 127.0.0.1 nên phải đặt OLLAMA_HOST để container truy cập được
#    (chỉ nên mở cho mạng Docker, không mở ra mạng ngoài).
docker compose --profile app up -d --build

# Giao diện: http://127.0.0.1:4200   (tài khoản ở mục 6.7)
```

- Cổng 5672 đã bị dịch vụ khác dùng: đặt thêm `RABBITMQ_PORT=5673 RABBITMQ_MGMT_PORT=15673` trước lệnh `docker compose`.
- Dừng: `docker compose --profile app down` (giữ dữ liệu).
- Môi trường thật: trong `.env` đặt `SPRING_PROFILES_ACTIVE=prod,ingest`, `KNOWLEDGE_HOST_DIR=./knowledge`, `ERP_DB_*`, `ERP_DEFAULT_COMPANY_ID`, `JWT_SECRET` (≥ 64 ký tự) và `APP_ADMIN_PASSWORD`, `APP_CHIEF_PASSWORD`, `APP_ACCOUNTANT_PASSWORD` (≥ 12 ký tự) để tạo tài khoản `admin`, `chief`, `accountant` ở lần chạy đầu. Chạy kèm reranker (`docker compose --profile app up -d reranker`). Tài khoản dev không được tạo. Cấu hình này **chưa được kiểm chứng với ERP thật**.

---

## 7. Kiểm thử & đánh giá

Backend cần **JDK 21** (`export JAVA_HOME=...`). Integration test cần Docker (Testcontainers: PostgreSQL+pgvector, RabbitMQ).

```bash
cd frontend && npm run lint && npm run build && npm test   # npm test cần Chrome (ChromeHeadless)
cd ../backend
./mvnw test                                           # Unit test
./mvnw verify                                         # Unit + integration test (cần Docker)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,eval   # Đánh giá rule & RAG → eval/reports/
```

Các chỉ số đánh giá chính:

| Thành phần | Chỉ số |
|---|---|
| Rule engine | Precision / Recall trên bộ chứng từ cài lỗi có nhãn |
| RAG | Hit@k, MRR, tỷ lệ trích dẫn đúng, faithfulness |
| Agent | Tỷ lệ đề xuất vượt qua kiểm chứng rule, tỷ lệ được chấp nhận |
| Hiệu năng | Latency P50/P95 cho giải thích lỗi, thời gian rà soát 1.000 chứng từ |

---

## 8. Xử lý sự cố thường gặp

| Hiện tượng | Nguyên nhân & cách xử lý |
|---|---|
| `SQLServerException: The driver could not establish a secure connection` | Thêm `encrypt=true;trustServerCertificate=true` vào `ERP_DB_URL`, kiểm tra VPN |
| `Login failed for user` | Sai tài khoản hoặc user chưa có quyền `db_datareader` trên DB |
| Ollama trả lời rất chậm / bị kill | Thiếu RAM — dùng model nhỏ hơn (`qwen2.5:3b`) hoặc tăng RAM cho Docker |
| `expected 1024 dimensions` khi ingest | `AI_EMBEDDING_DIMENSIONS` không khớp model embedding; đổi model thì phải tạo lại bảng vector & re-index |
| Cổng 5432 / 4200 bị chiếm | Đổi cổng trong `.env` / `docker-compose.yml`, hoặc dừng tiến trình đang chiếm |
| `npm i` lỗi `ENOENT mkdir node_modules/...` | Gặp trên ổ NTFS/fuseblk: build ở thư mục thuộc ổ Linux (copy `frontend/` sang rồi `npm ci`) |
| Nhập liệu ảnh/PDF scan trả 422 `ENTRY_LLM_EXTRACTION_REQUIRES_LOCAL_LLM` | Chỉ chạy với `AI_PROVIDER=ollama`; cần `ollama pull` mô hình vision |
| Docker Engine mới làm Testcontainers lỗi "client version 1.32 is too old" | Đã đặt `api.version=1.44` trong Failsafe (`backend/pom.xml`) |
| IntelliJ chậm, hết RAM | Tắt bớt plugin (SonarLint), tăng `-Xmx` cho IDE, hạn chế chạy Ollama song song khi build |

---

## 9. Tài liệu liên quan

| Tài liệu | Nội dung |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | Quy chuẩn code, cấu trúc thư mục, naming, lệnh build/test |
| [`docs/architecture.md`](docs/architecture.md) | Kiến trúc chi tiết, luồng dữ liệu, thiết kế CSDL, thiết kế Agent & RAG |
| [`docs/api-spec.md`](docs/api-spec.md) | Đặc tả RESTful API (có phụ lục trạng thái triển khai) |
| [`docs/erp-mapping.md`](docs/erp-mapping.md) | Ánh xạ cột ERP ↔ canonical model, điểm cần xác nhận với dữ liệu thật |
| `docs/adr/` | Các quyết định kiến trúc (Architecture Decision Records) |

---

## 10. Nhóm thực hiện

| Thành viên | MSSV | Phụ trách |
|---|---|---|
| Trần Thành Nguyên | | |
| | | |

Giảng viên hướng dẫn: ……………………
