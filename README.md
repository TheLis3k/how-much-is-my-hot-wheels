# How Much Is My Hot Wheels 🏎️

> A Spring Boot REST API that scrapes three marketplaces — **eBay, OLX and Vinted** — to value Hot Wheels die-cast cars on demand, using the **Hot Wheels Fandom Wiki** as its car catalogue.

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-brightgreen)
![MongoDB](https://img.shields.io/badge/MongoDB-7-green)
![Docker](https://img.shields.io/badge/Docker-Compose-blue)
![License](https://img.shields.io/badge/License-MIT-lightgrey)

---

## Why this project

Hot Wheels collectors have no central price index. Values are scattered across auction sites and second-hand marketplaces, with no consistent naming. This project solves that: it builds a catalogue of cars from the Fandom Wiki, scrapes marketplace listings for a car when you ask about it, stores the resulting valuations in MongoDB, and exposes a small REST API that answers questions like *"what is car X worth?"* and *"which car has the highest valuation in the database?"*. All prices are in **PLN**.

It was built to practice production-style Spring Boot — multi-source scraping of JavaScript-rendered pages (Playwright) and HTML parsing (JSoup), async and scheduled jobs, aggregation queries on MongoDB, layered architecture, and Docker-based local infrastructure.

---

## Key features

- **Multi-source scraping engine** — one dedicated scraper per source under [scrapper/engine/](src/main/java/pl/thelis3k/howmuchismyhotwheels/scrapper/engine/): eBay, OLX and Vinted for prices, Fandom Wiki for the catalogue.
- **Scraping stack** — [Microsoft Playwright](https://playwright.dev/java/) loads every page in headless Chromium; [JSoup](https://jsoup.org/) parses the Fandom Wiki tables.
- **On-demand valuations** — asking for a car starts a background job on a dedicated executor ([`AsyncConfig`](src/main/java/pl/thelis3k/howmuchismyhotwheels/config/AsyncConfig.java)) that scrapes eBay, Vinted and OLX one after another. The request itself returns immediately with whatever is already stored.
- **7-day freshness** — a valuation is fresh for 7 days. If any source is missing or older than that, the next request for the car scrapes all three again, at most once an hour per car.
- **Per-platform breakdown** — lowest, highest and "smart" average price for each marketplace, served by [`ValuationService`](src/main/java/pl/thelis3k/howmuchismyhotwheels/valuation/service/). From 5 offers up, the smart average drops the cheapest and most expensive 10% (at least one offer on each side).
- **Scheduled catalogue updates** — [`ScrapingScheduler`](src/main/java/pl/thelis3k/howmuchismyhotwheels/scrapper/scheduler/ScrapingScheduler.java) checks the current and next year every Monday at 4:00 and rescans all years on the 1st of each month at 3:00. It only updates the catalogue, not the prices.
- **Catalogue browsing** — search by name, list by release year, look up the car with the highest or lowest latest valuation.
- **Global exception handling** — single [`GlobalExceptionHandler`](src/main/java/pl/thelis3k/howmuchismyhotwheels/exception/GlobalExceptionHandler.java) translates errors into consistent JSON responses.
- **Dockerized infrastructure** — `docker compose up -d` brings up MongoDB and Mongo Express; Spring Boot's Docker Compose integration wires the app to it automatically in dev.
- **Spring Security wired in** — central [`SecurityConfig`](src/main/java/pl/thelis3k/howmuchismyhotwheels/config/SecurityConfig.java) filter chain, ready to add auth rules (currently open for local development).

---

## Architecture

```mermaid
flowchart LR
    Client[HTTP Client] -->|REST| Controller[HotWheelsController]

    Controller --> ValuationService
    Controller --> CarRepo[(HotWheelsCarRepository)]
    Controller --> ValRepo[(CarValuationRepository)]

    ValuationService --> CarRepo
    ValuationService -->|read and save| ValRepo
    ValuationService -->|async, one by one| PriceScrapers
    subgraph PriceScrapers[Price scrapers]
        Ebay[EbayScraper]
        Vinted[VintedScraper]
        Olx[OlxScraper]
    end

    Seeder[DataSeeder] -->|only if empty| Fandom[FandomScraper]
    Scheduler[ScrapingScheduler] -->|weekly and monthly| Fandom
    Fandom --> CarRepo

    CarRepo <--> Mongo[(MongoDB)]
    ValRepo <--> Mongo
```

- **Fandom Wiki** provides the catalogue of known cars. It is not a price source.
- **eBay, OLX, Vinted** provide listings, which are reduced to one `CarValuation` document per car, source and scrape.
- **Valuation queries** return the latest document from each source.

---

## Tech stack

| Layer        | Technology |
|--------------|------------|
| Language     | Java 21 |
| Framework    | Spring Boot 4 (Web MVC, Data MongoDB, Security, Validation) |
| Persistence  | MongoDB 7 |
| Scraping     | Microsoft Playwright 1.41, JSoup 1.17 |
| Async / jobs | `@Async` with custom executor (valuations), `@Scheduled` (catalogue) |
| Testing      | JUnit 5, Mockito |
| Tooling      | Maven, Lombok, Docker Compose, Spring Boot Docker Compose integration |

---

## API reference

Base URL: `http://localhost:8080/api`

| Method | Endpoint                          | Purpose |
|--------|-----------------------------------|---------|
| GET    | `/health`                         | Liveness probe — `{ "status": "UP" }` |
| GET    | `/stats`                          | Total cars in catalogue + how many have at least one valuation from any source |
| GET    | `/years`                          | Distinct release years available in the catalogue |
| GET    | `/cars/{year}`                    | All cars released in the given year, sorted by name |
| GET    | `/namevaluation/{name}`           | Cars whose name contains the given text (case-insensitive), without prices |
| GET    | `/valuation/{id}`                 | Full car details + latest valuation per platform; starts a background update if needed |
| GET    | `/valuation/max` &nbsp;/&nbsp; `/valuation/min` | Car with the highest / lowest smart average, counting only the latest valuation per car and platform (it may be older than 7 days); never starts an update |

The first request for a car returns `"globalStatus": "NOT_FOUND_UPDATING"` and no prices. Repeat it after a while to get the result; `NOT_FOUND` means that no source returned any offers.

Example:

```sh
curl http://localhost:8080/api/health
curl http://localhost:8080/api/valuation/max
curl http://localhost:8080/api/namevaluation/Mustang
```

---

## Project structure

```
src/main/java/pl/thelis3k/howmuchismyhotwheels/
├── HowMuchIsMyHotWheelsApplication.java
├── config/          # AsyncConfig, SecurityConfig, DataSeeder
├── controller/      # HotWheelsController + response DTOs
├── exception/       # GlobalExceptionHandler
├── hotwheels/       # Core domain: HotWheelsCar model + repository
├── scrapper/
│   ├── engine/      # One scraper per source (eBay, OLX, Vinted, Fandom)
│   └── scheduler/   # ScrapingScheduler — weekly and monthly catalogue updates
├── util/            # PriceUtil — price parsing helpers
└── valuation/       # Valuation model, repository, DTOs, service
```

---

## Getting started

### Prerequisites
- JDK 21
- Maven (or use the bundled `./mvnw`)
- Docker & Docker Compose

### Run locally

```sh
# 1. Configure environment (optional, defaults: admin / password / hotwheels_db)
cp .env.example .env          # set your own MongoDB credentials

# 2. Start MongoDB + Mongo Express
docker compose up -d

# 3. Run the app
./mvnw spring-boot:run
```

- API:           http://localhost:8080/api/health
- Mongo Express: http://localhost:8081

Both Docker Compose and the app read `.env`. Both containers are reachable from this machine only. MongoDB applies the credentials only when its data volume is first created, so set them before the first start.

On the first start the catalogue is empty, so the app scrapes every year since 1968 from the Fandom Wiki. This takes several minutes. Later starts skip this step.

### Run the tests

```sh
./mvnw clean verify                        # unit tests, no MongoDB or scraping
RUN_MONGO_TESTS=true ./mvnw clean verify   # also loads the full context, needs MongoDB running
```

---

## Roadmap

- [ ] Integration tests (Testcontainers for MongoDB, WireMock for scrapers)
- [ ] GitHub Actions CI (build, test, lint, container image)
- [ ] Etsy as an additional price source
- [ ] Currency normalization (PLN / EUR / USD) with daily FX rates
- [ ] Caching layer for valuation responses (Caffeine / Redis)
- [ ] OpenAPI / Swagger UI documentation
- [ ] Real authentication (JWT) and per-user collections
- [ ] Minimal frontend (React or HTMX) and deployment to Fly.io / Render

---

## License

[MIT](LICENSE)

## Author

Built by **[@TheLis3k](https://github.com/TheLis3k)**. Feedback and PRs welcome.
