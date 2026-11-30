# TradeNest: independent microservice dashboards

This archive adds a dedicated browser dashboard to each backend microservice without merging the services or changing their ports.

## Dashboard URLs

| Service | URL | Dashboard purpose |
|---|---|---|
| API Gateway | http://localhost:8080 | Existing main TradeNest application; now includes links to the service consoles |
| Auth Service | http://localhost:8081 | Register/sign in and inspect the authenticated profile |
| Market Service | http://localhost:8082 | Stock quotes, market status and market events |
| Trading Service | http://localhost:8083 | Authenticated portfolio and order history |
| Analytics Service | http://localhost:8084 | Authenticated portfolio analytics and insights |

## Apply safely

1. Stop the five currently running TradeNest Java processes with `Ctrl+C` in their five terminals.
2. Extract this archive into a new folder, for example `C:\Users\<you>\Dev\TradeNest-Dashboard-Edition`. Do not extract over the old project as a first step.
3. If you want to retain the existing local H2 test accounts and data, copy the old project's `data` folder into the new project root. Do not copy old `target` folders.
4. Open the new folder in VS Code and run from its root:

   ```powershell
   mvn package "-Dmaven.compiler.proc=full" -DskipTests
   ```

5. Open five PowerShell terminals, one per service. In each terminal, set the same local development secrets before launching its jar:

   ```powershell
   $env:JWT_SECRET="dev-only-secret-change-me-before-deploying-0123456789"
   $env:INTERNAL_KEY="dev-internal-key-change-me"
   ```

   Then run the matching command:

   ```powershell
   java -jar auth-service/target/auth-service-2.0.0.jar
   java -jar market-service/target/market-service-2.0.0.jar
   java -jar trading-service/target/trading-service-2.0.0.jar
   java -jar analytics-service/target/analytics-service-2.0.0.jar
   java -jar api-gateway/target/api-gateway-2.0.0.jar
   ```

6. Open the five dashboard URLs above. Auth, Trading and Analytics dashboards support local sign-in. Use your existing TradeNest account or create one from the Auth dashboard. Sign-in from each separate port is stored per browser origin, so sign in separately on Trading and Analytics.

## Security and implementation notes

- The dashboards are static pages served by their own Spring Boot application. They do not create additional services or ports.
- Existing protected endpoints remain protected by JWT. Only the static dashboard files are public; Auth registration/login and Market's existing public market-data endpoints retain their original access rules.
- Local CORS is enabled for `localhost` and `127.0.0.1` origins so the Trading and Analytics dashboards can obtain a JWT from Auth Service. This is intended for local development, not a public production deployment.
- The Market dashboard uses the existing public market endpoints. Trading and Analytics dashboards call their respective existing authenticated APIs.
- The dashboards show simulated TradeNest market data, not live exchange quotes.
