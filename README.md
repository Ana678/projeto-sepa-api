# SEPA Fichas

Backend Spring Boot para as regras de negócio e o controle de fichas mensais do SEPA.

## Requisitos

- Java 21
- PostgreSQL 16 ou superior instalado localmente **ou** Docker com Docker Compose v2
- VS Code com as extensões **Extension Pack for Java** e **Debugger for Java** (opcional)

O Maven Wrapper (`./mvnw`) já está incluído, então não é necessário instalar Maven.

## Configurar PostgreSQL local

A aplicação espera, por padrão, os seguintes dados:

| Configuração | Valor |
|---|---|
| Host | `localhost` |
| Porta | `5432` |
| Banco | `sepa` |
| Usuário | `sepa` |
| Senha | `sepa_dev` |

Inicie o serviço PostgreSQL. No macOS com Homebrew, por exemplo:

```bash
brew services start postgresql@16
```

Crie o usuário e o banco de desenvolvimento como administrador do PostgreSQL (no macOS com Homebrew, normalmente o usuário da instalação):

```bash
psql -d postgres
```

No prompt `psql`:

```sql
CREATE ROLE sepa WITH LOGIN PASSWORD 'sepa_dev';
CREATE DATABASE sepa OWNER sepa;
\q
```

Se o papel ou o banco já existirem, não os recrie. Verifique a conexão:

```bash
pg_isready -h localhost -p 5432
psql -h localhost -U sepa -d sepa -c 'select current_database();'
```

## Alternativa: PostgreSQL com Docker

O `docker-compose.yml` cria o mesmo banco de desenvolvimento na porta `5433`. É necessário instalar e iniciar o Docker Desktop (ou Docker Engine) e ter Docker Compose v2.

```bash
docker compose up -d --wait db
docker compose ps
```

Pare o banco com `docker compose down`. Os dados ficam no volume `sepa-postgres-data`; `docker compose down -v` também remove esse volume.

## Executar a aplicação

Com o PostgreSQL local ativo e configurado:

```bash
./mvnw spring-boot:run
```

A aplicação inicia na porta `8080`. Verifique o endpoint de saúde em outro terminal:

```bash
curl http://localhost:8080/actuator/health
```

Resposta esperada:

```json
{"status":"UP"}
```

Para usar o banco no Docker, inicie-o e informe a porta publicada pelo Compose:

```bash
docker compose up -d --wait db
DB_PORT=5433 ./mvnw spring-boot:run
```

## Executar pelo VS Code

Abra a pasta do projeto no VS Code e selecione uma configuração na aba **Run and Debug**:

- **Launch SEPA Fichas (Local PostgreSQL)**: usa PostgreSQL local na porta `5432`, banco `sepa`, usuário `sepa` e senha de desenvolvimento `sepa_dev`.
- **Launch SEPA Fichas (Docker PostgreSQL)**: executa a tarefa **Start SEPA database**, que inicia o PostgreSQL na porta `5433`, e depois inicia a aplicação. Requer Docker ativo.

As configurações estão em `.vscode/launch.json` e `.vscode/tasks.json`. A configuração local não precisa de Docker. Também é possível iniciar pela classe principal `br.ufrn.imd.sepa.SepaFichasApplication`.

## Testes e compilação

Testes das regras de negócio:

```bash
./mvnw -Dtest=MonthlyFormValidatorTest,PermissionRuleTest test
```

Suíte completa (com PostgreSQL ativo):

```bash
./mvnw test
```

Compilação sem executar testes:

```bash
./mvnw clean package -DskipTests
```

## Configuração por variáveis de ambiente

Os valores de conexão podem ser alterados sem editar o código:

| Variável | Padrão |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `5432` |
| `DB_NAME` | `sepa` |
| `DB_USER` | `sepa` |
| `DB_PASSWORD` | `sepa_dev` |

Exemplo para usar outro host e outra porta:

```bash
DB_HOST=localhost DB_PORT=5433 ./mvnw spring-boot:run
```

## Estado atual

O projeto contém entidades JPA, validação de ficha mensal, regra de permissão, testes unitários e o endpoint de saúde do Actuator. Ainda não há controllers REST para criação, edição, envio ou validação de fichas; os testes das regras executam o código Java diretamente.

As regras de duplo vínculo, exceção de supervisor e regularização em 15 dias seguem definições preliminares do plano de projeto e devem ser confirmadas com os responsáveis pelo processo antes da publicação em produção.
