# Deploying ClearPath on Azure (low-cost)

**Cheapest option first: no backend at all.** The site already works in "static mode" (it reads `frontend/guides.json` and searches in the browser). Host only `frontend/` on Azure Static Web Apps (Free plan) and you pay nothing for compute or database. Add the Function + Table below only when you want the API.

Architecture: Static Web Apps (Free) -> Azure Function (Java 21, Consumption plan) -> Azure Table Storage (same storage account the Function App needs anyway).

## Costs, honestly
- Consumption plan: 1 million executions and 400,000 GB-s per month are free per subscription (Microsoft pricing page; check the current numbers for your region). The **storage account is not covered** by that grant; for a few KB of data it normally costs paise per month.
- New Azure accounts need a card for sign-up. Free credits expire after a set period; after that you pay-as-you-go **only for what you use**.
- Protect yourself: in the portal open *Cost Management -> Budgets* and create a small budget (e.g. Rs 100) with an e-mail alert. To stop all charges, delete everything: `az group delete -n clearpath-rg`.
- Microsoft now recommends Flex Consumption for new apps (smaller free grant, more features); Consumption still works and has the larger grant.

## Steps (Azure CLI + Java 21 + Maven)
Replace `<store>` (3-24 lowercase letters/digits, globally unique) and `<app>` (globally unique).
```bash
az login
az group create -n clearpath-rg -l centralindia
az storage account create -n <store> -g clearpath-rg -l centralindia --sku Standard_LRS --min-tls-version TLS1_2 --allow-blob-public-access false
az functionapp create -g clearpath-rg -n <app> --storage-account <store> --consumption-plan-location centralindia \
   --os-type Linux --runtime java --runtime-version 21 --functions-version 4
```
1. **Test and build:** `cd azure && mvn package`
2. **Deploy:** `mvn azure-functions:deploy -DfunctionAppName=<app> -DresourceGroup=clearpath-rg -DazureRegion=centralindia`
   (if the plugin gives trouble, install Azure Functions Core Tools and run `func azure functionapp publish <app>` inside `azure/target/azure-functions/<app>`).
3. **Seed the guides:**
   ```bash
   export STORAGE_CONNECTION=$(az storage account show-connection-string -n <store> -g clearpath-rg --query connectionString -o tsv)
   mvn -q dependency:build-classpath -Dmdep.outputFile=cp.txt
   java -cp target/classes:$(cat cp.txt) clearpath.Seeder ../data/guides.json
   ```
   The connection string is a secret: never commit it or paste it into the frontend.
4. **Test the API:** `curl https://<app>.azurewebsites.net/api/guides` and `curl "https://<app>.azurewebsites.net/api/search?q=pan"`
5. **Host the frontend (free):**
   ```bash
   az staticwebapp create -n clearpath-web -g clearpath-rg -l eastasia --sku Free
   TOKEN=$(az staticwebapp secrets list -n clearpath-web -g clearpath-rg --query properties.apiKey -o tsv)
   # edit frontend/config.js first: API_URL: "https://<app>.azurewebsites.net/api"
   npx @azure/static-web-apps-cli deploy ./frontend --deployment-token $TOKEN --env production
   ```
6. **Allow the site to call the API (CORS):**
   `az functionapp cors add -g clearpath-rg -n <app> --allowed-origins https://<your-static-web-app-hostname>`
   (hostname: `az staticwebapp show -n clearpath-web -g clearpath-rg --query defaultHostname -o tsv`). Do not use `*` in production.

## Notes
- Table Storage limits one text property to about 32,000 characters; each guide is well under this.
- The Function is anonymous and read-only (GET). Personal-number detection, no query logging and the official-link allowlist work exactly as in the AWS version.
- If the API is down, the website falls back to the bundled `guides.json`.
