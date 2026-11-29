# Desafio Técnico: Conta Remunerada
Construir uma conta remunerada: o cliente abre uma conta, entra com número e senha, deposita e saca dinheiro, e o saldo rende juros todos os dias, inclusive em fins de semana e feriados. Uma vez por dia, de madrugada, um processo chamado fechamento credita os juros em todas as contas.

Implementação do desafio técnico fornecido: Java 25 + Spring Boot 4.0.6 + Spring Data JPA/Hibernate, React 18 + Vite + PrimeReact 10 e H2 persistente. A API concentra as regras financeiras; o frontend apenas valida o preenchimento, formata e envia valores.

## Executar com um comando

Pré-requisito: Docker Engine/Docker Desktop com Docker Compose v2 e conexão à internet no primeiro build.

```sh
docker compose up --build
```

| Serviço    | Endereço                              |
| ---------- | ------------------------------------- |
| front      | http://localhost:9000                 |
| api        | http://localhost:8081                 |
| saude      | http://localhost:8081/actuator/health |
| h2-console | http://localhost:8082                 |

O arquivo se chama docker-compose.yml e os serviços são exatamente db, app e front. O banco é criado sem dados de demonstração e sem taxa inicial. Abra uma conta na interface para começar.

Para executar em segundo plano, use docker compose up -d --build. Para parar, use docker compose down. O volume h2-data preserva os dados entre execuções. docker compose down -v apaga o banco: use somente quando quiser reiniciar a demonstração do zero.

### H2 Console

- Driver: org.h2.Driver
- JDBC URL: jdbc:h2:tcp://localhost:9092/./conta
- Usuário: sa
- Senha do banco: conta-local (padrão de desenvolvimento)

A URL acima é usada **dentro do Console**, que está no mesmo serviço do servidor H2. Não precisa expor a porta TCP 9092 ao computador. A API conecta usando jdbc:h2:tcp://db:9092/./conta. O Console só é publicado em 127.0.0.1:8082.

Copie .env.example para .env para personalizar DB_PASSWORD antes da primeira inicialização. Um volume existente conserva a senha usada ao criar o banco. A senha administrativa das configurações do Console é separada, console-local-2026, configurável por H2_CONSOLE_ADMIN_PASSWORD no serviço db; não é a senha para acessar as tabelas. Não há Console embutido no backend.

## Usar a aplicação

1. Clique em Abrir conta, informe titular e senha com pelo menos seis caracteres.
2. O backend gera um número único. O frontend mostra esse número e faz uma segunda chamada de login automaticamente.
3. No painel, deposite, saque, consulte o extrato e use Atualizar. O saldo também é consultado a cada 30 segundos enquanto a aba estiver visível.
4. Defina a taxa pela API e execute fechamentos usando os exemplos em docs/API.http.
5. Sair descarta o token da aba. O token também expira em uma hora; nesse caso a interface retorna ao login com uma mensagem.

### Exemplo de taxa e fechamento

```sh
curl -X PUT http://localhost:8081/taxa -H "Content-Type: application/json" -d '{"taxaDiaria":"0.0003"}'
curl -X POST "http://localhost:8081/fechamentos?data=2026-01-01"
curl -X GET http://localhost:8081/fechamentos/2026-01-01
```

A taxa é uma **fração decimal**: 0.0003 equivale a 0,0300% ao dia. A data de exemplo deve estar no passado ou ser hoje; qualquer data futura retorna 422. No Windows PowerShell, use curl.exe ou os exemplos do arquivo API.http no editor.

O POST responde só depois de concluir. O GET pode retornar EM_ANDAMENTO, CONCLUIDO ou ERRO. O campo contasProcessadas conta todas as contas avaliadas, inclusive as que não receberam juros.

## Executar localmente sem Docker

Instale JDK 25, Maven 3.9+ e Node.js 22.12+ (ou versão mais recente compatível com Vite).

Terminal 1:

```sh
cd server
mvn spring-boot:run
```

Terminal 2:

```sh
cd web
npm ci
npm run dev
```

## Uso de IA e revisão

Este projeto foi gerado com assistência do OpenAI Codex, incluindo estrutura, código e testes. 

Durante a implementação, a inicialização do H2 Console foi gerada inicialmente com uma senha administrativa em texto simples. A execução real revelou que H2 2.3.232 exige encodeAdminPassword e comprimento mínimo de 12 caracteres; o código foi corrigido para usar uma senha administrativa separada. A formatação inicial da tela passava saldos por Number; a revisão detectou perda de precisão potencial para DECIMAL(19,2), e a implementação foi substituída por formatação textual com testes para o maior saldo. 
