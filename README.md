# ClearPath
Beginner-friendly guides for PAN, Aadhaar, banking, DigiLocker, passport, voter ID, EPF and online-fraud reporting (11 guides, 14 sample forms). Static site (HTML/CSS/JS) + serverless API (API Gateway HTTP API → Lambda Java 21 → DynamoDB). The browser code stays HTML/CSS/JavaScript; the backend is Java.

```
frontend/   index.html, style.css, app.js, config.js
backend/    pom.xml, src/main/java/app/{Handler,GuideStore,DynamoGuideStore,InMemoryGuideStore,Seeder,LocalServer}.java
            src/test/java/app/HandlerTest.java
data/       guides.json             (sample data)
template.yaml                       (AWS SAM)
```

## Run the website only (no Java, no AWS)
```
cp data/guides.json frontend/guides.json   # only needed after editing guides
cd frontend && python -m http.server 8080  # open http://localhost:8080 (do not open index.html by double-click)
```
`config.js` has `API_URL: ""`, so the site reads `guides.json` and searches in the browser. Set `API_URL` to the deployed API to use AWS; if the API is unreachable the site falls back to the local file.

## Run locally with the Java API
Needs JDK 21 and Maven.
```
cd backend && mvn package                       # compiles, runs tests, builds target/guides-api.jar
java -cp target/guides-api.jar app.LocalServer ../data/guides.json   # API on :8000
cd ../frontend && python -m http.server 8080    # or any static server; open http://localhost:8080
```

## Deploy to AWS
Prereqs: JDK 21, Maven, AWS account, AWS CLI configured (`aws configure`), [SAM CLI](https://docs.aws.amazon.com/serverless-application-model/latest/developerguide/install-sam-cli.html).
1. `sam build && sam deploy --guided` (stack name e.g. `clearpath`). Note outputs **ApiUrl** and **TableName**.
2. Seed data (after `mvn -f backend package`): `java -cp backend/target/guides-api.jar app.Seeder <TableName> data/guides.json <region>`. Each item stores the guide as a `json` string plus `id`, `title`, `category`.
3. Test: `curl <ApiUrl>/guides` and `curl "<ApiUrl>/search?q=pan"`.
4. Put `ApiUrl` in `frontend/config.js` (`API_URL`).
5. Host the frontend: create a private S3 bucket, `aws s3 sync frontend/ s3://<bucket>`, then create a CloudFront distribution with the bucket as origin (Origin Access Control, default root object `index.html`, HTTPS redirect).
6. Lock CORS: `sam deploy --parameter-overrides AllowedOrigin=https://<your-cloudfront-domain>`.
Teardown: empty the bucket, then `sam delete`.

## Privacy and security
- The site never asks for or stores personal data. `/search` rejects queries that look like Aadhaar, PAN, phone/account numbers or e-mail, and queries are not logged (errors log only the exception type).
- API is read-only (GET), Java Lambda uses SnapStart to cut cold starts; its role has read-only DynamoDB access, table is encrypted with point-in-time recovery, API is throttled.
- Frontend builds the DOM with `textContent`-style APIs (no `innerHTML`), uses a Content-Security-Policy, and opens external links with `noopener noreferrer`. Browser storage holds only checklist tick states.

## Accuracy and official-source verification
- Every external link must be on the HTTPS allowlist in `Handler.java` (`ALLOWED_LINK_DOMAINS`); the test suite fails if a guide links elsewhere.
- Each guide has `last_verified` (a date) or `null`. The UI shows "Not yet reviewed against official site" for `null`. Only set a date after a person has compared the guide with the official site and the Gazette/circular it relies on.
- PAN guide: checked 25 Oct 2026 against search results that agree on: PAN can be applied via Income Tax portal, Protean (NSDL) and UTIITSL; instant e-PAN via Aadhaar is free; Aadhaar-linked mobile needed. Those results came from secondary sites, so confirm on incometax.gov.in before publishing.
- Fees and deadlines change often, so guides intentionally avoid quoting amounts; they point to the official page.

## Ideas to extend
Hindi/Tamil translations, admin tool to add guides, DynamoDB-backed feedback ("Was this helpful?") with no personal data, CloudWatch alarm on 5xx.

## Sample forms
Every official link has a `sample_forms` entry (blank layout, filled example, field-by-field explanation). They are **illustrative mock-ups with fictional data**, not copies of government forms; a test fails if a link has no sample. Compare each with the live form before setting `last_verified`.

## Changing the name
The brand appears in `frontend/index.html` (title, header) and this README.

## If you don't see the sample forms
You are probably seeing a cached copy. Hard-refresh (Ctrl+Shift+R) or clear the site data; the site now also asks the server for a fresh `guides.json`. Remember to copy `data/guides.json` to `frontend/guides.json` after editing.
