# TP – Concurrence et résilience en architecture multi-instances

**Étudiante :** Fatima Zohra Ait Boutargante
**Filière :** 5e année, Développement Digital et Systèmes d'Information (DSI), EMSI Marrakech

---

## 1. Objectif

Ce TP vérifie qu'un service d'emprunt de livres déployé en trois instances reste cohérent sous charge concurrente, et qu'il continue de répondre lorsqu'un service dont il dépend (`pricing-service`) devient indisponible.

## 2. Environnement

Le stack est lancé avec Docker Compose : une base MySQL, `pricing-service` (port 8082) et trois instances de `book-service` (ports 8081, 8083 et 8084). Les instances partagent la même base de données.

## 3. Résultats

### 3.1 Vérification de l'état des services

*Insérer la capture `captures/01_health_up.png` : les quatre appels `/actuator/health` renvoient `status":"UP"`.*

### 3.2 Test de charge : 50 emprunts en parallèle

Un livre `TP-Concurrency` est créé avec un stock de 10, puis 50 requêtes d'emprunt sont réparties sur les trois instances.

*Insérer la capture `captures/02_loadtest_50.png` (résultat de `./loadtest.sh BOOK_ID 50`).*

Commentaire à adapter à votre résultat réel : sur 50 requêtes, 10 ont réussi (code 200) et 40 ont reçu un code 409, ce qui correspond exactement au stock disponible. Aucune erreur « Other » n'a été observée.

### 3.3 Stock final

*Insérer la capture `captures/03_stock_final_zero.png` (`curl /api/books`, stock = 0).*

Le stock final est de 0 et n'est jamais descendu en dessous de zéro, malgré les requêtes simultanées arrivant sur des instances différentes.

### 3.4 Résilience : `pricing-service` arrêté

Après `docker compose stop pricing-service`, un livre `TP-Fallback` (stock 10) est créé et 30 requêtes sont envoyées.

*Insérer la capture `captures/04_fallback_price_0.png` (résultat du test et extrait de `success.txt` avec `"price":0.0`).*

Les emprunts réussissent toujours (environ 10 succès, 20 conflits), avec un prix de repli égal à 0.0 au lieu d'une erreur côté client.

### 3.5 Observabilité

*Insérer la capture `captures/05_metrics_resilience.png` (`/actuator/metrics` filtré sur « resilience »).*

Les métriques `resilience4j.retry.calls` et `resilience4j.circuitbreaker.calls` sont présentes. Pendant que pricing est arrêté, les tentatives de Retry augmentent, puis le circuit breaker passe à l'état OPEN et rejette les appels suivants sans solliciter le réseau, avant de tester à nouveau en HALF_OPEN.

## 4. Conclusion

Le verrou de base de données est nécessaire en multi-instances, car chaque instance possède sa propre mémoire : un `synchronized` ou un contrôle en Java ne protège que les threads d'une seule JVM, alors que trois instances peuvent lire le même stock au même moment. `SELECT ... FOR UPDATE` (`findByIdForUpdate`) place le verrou sur la ligne dans MySQL, point commun à toutes les instances, ce qui sérialise les décréments et empêche le stock de devenir négatif ou incohérent.

Le circuit breaker protège `book-service` d'un service en panne : après un certain taux d'échecs, il ouvre le circuit et rejette immédiatement les appels, au lieu de bloquer des threads sur des timeouts et d'aggraver la panne. Le fallback fournit une réponse dégradée (prix à 0.0) pour que l'emprunt, fonction principale, reste disponible, et le Retry absorbe les erreurs passagères avant d'abandonner.
