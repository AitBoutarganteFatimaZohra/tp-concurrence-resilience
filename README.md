# TP – Concurrence et résilience (book-service / pricing-service)

Ce projet contient le TP complet : deux microservices Spring Boot 3 (Java 17), une base MySQL 8, un `docker-compose.yml` qui lance trois instances de `book-service`, et les deux scripts de test de charge (Bash et PowerShell).

## Architecture

- `mysql` : base `booksdb`, partagée par les trois instances de `book-service`.
- `pricing-service` : port 8082, expose `GET /api/price/{bookId}` et renvoie un prix toujours supérieur à 0.
- `book-service-1`, `book-service-2`, `book-service-3` : ports 8081, 8083 et 8084 (le port interne est 8080). Même image, même base.

L'emprunt (`POST /api/books/{id}/borrow`) se déroule en deux temps. D'abord une transaction courte lit le livre avec `findByIdForUpdate()` (`SELECT ... FOR UPDATE`), vérifie le stock et le décrémente ; elle est validée avant tout appel réseau. Ensuite le service appelle `pricing-service` à travers Retry puis CircuitBreaker (Resilience4j). Si l'appel échoue, le prix de repli est `0.0`.

Réponses de l'API : 200 pour un emprunt réussi, 409 quand le stock est épuisé, 404 pour un livre inconnu, 201 à la création d'un livre.

## Démarrage

```bash
docker compose up -d --build
```

Le premier démarrage télécharge les dépendances Maven et peut durer quelques minutes. `book-service-1` démarre en premier (il crée la table), puis les instances 2 et 3.

Vérification (chaque commande doit renvoyer `"status":"UP"`) :

```bash
curl -s http://localhost:8082/actuator/health
curl -s http://localhost:8081/actuator/health
curl -s http://localhost:8083/actuator/health
curl -s http://localhost:8084/actuator/health
```

## Déroulé du TP

**Partie A – données de test**

```bash
curl -X POST http://localhost:8081/api/books -H "Content-Type: application/json" \
  -d '{"title":"TP-Concurrency","author":"Demo","stock":10}'
curl -s http://localhost:8081/api/books
```

Noter l'`id` du livre : c'est `BOOK_ID`.

**Partie B – emprunt simple**

```bash
curl -X POST http://localhost:8081/api/books/BOOK_ID/borrow
```

**Partie C – test de charge (Linux, Mac, Git Bash, WSL)**

```bash
./loadtest.sh BOOK_ID 50
```

Résultat attendu avec un stock de 10 : environ 10 réponses 200, environ 40 réponses 409, aucune autre erreur.

**Partie D – test de charge (PowerShell)**

```powershell
.\loadtest.ps1 -BookId BOOK_ID -Requests 50
```

**Partie E – stock jamais négatif**

```bash
curl -s http://localhost:8081/api/books
```

Le livre `TP-Concurrency` doit avoir `stock = 0`.

**Partie F – pricing arrêté, fallback**

```bash
docker compose stop pricing-service
curl -X POST http://localhost:8081/api/books -H "Content-Type: application/json" \
  -d '{"title":"TP-Fallback","author":"Demo","stock":10}'
curl -s http://localhost:8081/api/books
./loadtest.sh ID_FALLBACK 30
docker compose start pricing-service
```

Environ 10 succès et 20 conflits. Dans le fichier `success.txt` affiché à la fin du script, chaque JSON contient `"price":0.0` et `"fallback":true`.

**Partie G – métriques Actuator**

L'exposition de `/actuator/metrics` est déjà configurée dans `book-service/src/main/resources/application.yml` (`health,info,metrics`), ainsi que le niveau de log `io.github.resilience4j: INFO`. Il n'y a donc pas de rebuild supplémentaire à faire si vous avez lancé le stack avec ce projet.

```bash
curl -s http://localhost:8081/actuator/metrics | grep -i resilience
curl -s "http://localhost:8081/actuator/metrics/resilience4j.retry.calls"
curl -s "http://localhost:8081/actuator/metrics/resilience4j.circuitbreaker.calls"
curl -s "http://localhost:8081/actuator/metrics/resilience4j.circuitbreaker.state"
docker compose logs -f book-service-1
```

Les métriques Resilience4j n'apparaissent qu'après les premiers appels à `pricing-service`. Lancez donc au moins un emprunt avant de consulter la liste. Les transitions CLOSED, OPEN et HALF_OPEN du circuit breaker se voient dans les logs de `book-service-1` pendant que pricing est arrêté. Les noms de métriques peuvent légèrement varier selon la version.

## Dépannage rapide

- Une colonne « Other » non nulle indique en général un service pas encore UP, ou un mauvais `BOOK_ID`.
- Si un port est déjà occupé sur votre machine (8081 à 8084), modifiez la partie gauche du mapping dans `docker-compose.yml`.
- Pour tout remettre à zéro : `docker compose down -v`.
- Scripts `.sh` : ils doivent garder des fins de ligne LF (Git Bash ou WSL sous Windows).

## Rendu

Les captures sont à placer dans `captures/` (voir `captures/LISEZ-MOI.txt`). Le modèle de rapport est dans `RAPPORT.md`, conclusion incluse.
