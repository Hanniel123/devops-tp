# Documentation Jenkins — pipeline Docker

## 1. Objectif

Ce projet utilise Jenkins pour automatiser le cycle complet de l'application Python `sum.py` :

1. construire une image Docker ;
2. démarrer un conteneur à partir de cette image ;
3. exécuter une série de tests dans le conteneur ;
4. publier l'image sur Docker Hub ;
5. arrêter et supprimer le conteneur, même si une étape échoue.

Le pipeline est défini dans [Jenkinsfile](Jenkinsfile). Les autres éléments importants sont :

- [Dockerfile](Dockerfile) : construit l'image Python ;
- [sum.py](sum.py) : additionne deux nombres reçus en arguments ;
- [test_variables.txt](test_variables.txt) : contient les cas de test ;
- [README.md](README.md) : décrit l'utilisation Docker de base.

## 2. Fonctionnement général

Le pipeline est déclaré avec `agent any` : il peut être exécuté sur n'importe quel agent Jenkins disponible.

Le paramètre `OS` permet de choisir la famille de commandes utilisée :

- `Linux` (valeur par défaut) : commandes `sh` ;
- toute autre valeur : commandes `bat`.

Dans la version actuelle, le choix de l'OS est appliqué aux étapes `Build`, `Test` et `Deploy`, mais les étapes `Run` et le nettoyage final utilisent encore `sh`. Le pipeline est donc pleinement fiable sur Linux. Pour une exécution Windows, les étapes `Run` et `post` doivent être adaptées.

## 3. Prérequis Jenkins

### 3.1. Docker

L'agent Jenkins doit avoir :

- Docker installé ;
- l'utilisateur exécutant Jenkins autorisé à lancer `docker` ;
- accès au démon Docker ;
- accès Internet pour télécharger l'image de base et publier sur Docker Hub.

Le pipeline utilise l'image de base définie dans le `Dockerfile` :

```text
python:3.13.0-alpine3.20
```

### 3.2. Fichiers du projet

Le dépôt doit être disponible sur l'agent Jenkins. Le pipeline lit le fichier de tests avec :

```groovy
readFile(env.TEST_FILE_PATH)
```

`TEST_FILE_PATH` vaut `/app/test_variables.txt`. Cela signifie que, sur l'agent Jenkins, le fichier doit être accessible à cet emplacement absolu. Avec une installation Jenkins standard, il peut être nécessaire d'ajuster cette variable pour utiliser le chemin du workspace, par exemple :

```groovy
TEST_FILE_PATH = "${WORKSPACE}/test_variables.txt"
```

La valeur doit être adaptée à l'environnement réel de Jenkins.

### 3.3. Identifiants Docker Hub

L'étape `Deploy` attend un identifiant Jenkins de type **Username with password** nommé :

```text
dockerhub-credentials
```

Les valeurs sont exposées au pipeline sous les noms `USER` et `PASS`.

Le pipeline attend également une variable d'environnement Jenkins globale nommée :

```text
DOCKERHUB_USER
```

Elle doit contenir le nom d'utilisateur Docker Hub utilisé dans le nom de l'image, par exemple :

```text
DOCKERHUB_USER=mon-utilisateur
```

Sans ces deux configurations, l'étape `Deploy` échoue.

## 4. Variables du pipeline

Les variables d'environnement définies dans `Jenkinsfile` sont :

| Variable | Valeur | Rôle |
|---|---|---|
| `IMAGE_NAME` | `sum-python-app` | Nom local de l'image Docker |
| `CONTAINER_ID` | vide au départ | Identifiant du conteneur lancé |
| `DIR_PATH` | `/app` | Répertoire de travail dans l'image |
| `SUM_PY_PATH` | `/app/sum.py` | Chemin du script dans le conteneur |
| `TEST_FILE_PATH` | `/app/test_variables.txt` | Fichier de cas de test lu par Jenkins |

`DIR_PATH` est déclaré mais n'est pas utilisé directement par le pipeline.

## 5. Déroulement du pipeline

### 5.1. Étape `Build`

La commande exécutée est :

```bash
docker build -t sum-python-app .
```

Le contexte de build est le répertoire courant. Le `Dockerfile` :

- part de `python:3.13.0-alpine3.20` ;
- définit `/app` comme répertoire de travail ;
- copie le contenu du dépôt dans `/app` ;
- lance `tail -f /dev/null` pour garder le conteneur actif.

Cette commande `tail` permet au pipeline de démarrer le conteneur une fois, puis d'exécuter plusieurs tests avec `docker exec`.

### 5.2. Étape `Run`

Le pipeline lance un conteneur en arrière-plan :

```bash
docker run -d sum-python-app
```

La sortie standard de cette commande est l'identifiant du conteneur. Jenkins le récupère avec `returnStdout`, le nettoie avec `trim()` et le mémorise dans `CONTAINER_ID`.

Cette étape utilise actuellement `sh`, même lorsque `OS` vaut une autre valeur que `Linux`.

### 5.3. Étape `Test`

Jenkins lit `test_variables.txt` puis traite chaque ligne non vide. Chaque ligne doit contenir trois valeurs séparées par des espaces :

```text
argument1 argument2 résultat_attendu
```

Exemple :

```text
5 10 15
3.5 7.2 10.7
-2 4 2
```

Pour chaque ligne, le pipeline exécute dans le conteneur :

```bash
docker exec <CONTAINER_ID> python3 /app/sum.py <argument1> <argument2>
```

Le résultat affiché par `sum.py` est converti en nombre flottant puis comparé au résultat attendu. Le test est considéré comme réussi lorsque les deux valeurs sont égales.

Le script `sum.py` arrondit le résultat à quatre décimales. Les données de `test_variables.txt` doivent donc être compatibles avec ce comportement.

Les messages affichés dans Jenkins sont :

```text
TEST (5 + 10) PASSED
```

ou, en cas d'échec :

```text
TEST (5 + 10) FAILED : attendu 15.0, obtenu ...
```

Un échec appelle `error`, ce qui marque le pipeline en échec et empêche normalement la publication Docker Hub.

### 5.4. Étape `Deploy`

Après les tests, Jenkins se connecte à Docker Hub avec les identifiants configurés :

```bash
docker login -u <USER> -p <PASS>
```

Puis il ajoute un tag à l'image locale :

```bash
docker tag sum-python-app <DOCKERHUB_USER>/sum-python-app:latest
```

Enfin, il publie l'image :

```bash
docker push <DOCKERHUB_USER>/sum-python-app:latest
```

La publication produit donc une image dont le nom complet est :

```text
<DOCKERHUB_USER>/sum-python-app:latest
```

### 5.5. Nettoyage

La section `post { always { ... } }` tente toujours de nettoyer le conteneur :

```bash
docker stop <CONTAINER_ID>
docker rm <CONTAINER_ID>
```

Les commandes utilisent `returnStatus: true`, donc une erreur de nettoyage ne remplace pas le statut principal du pipeline.

Si aucun identifiant valide n'a été enregistré, Jenkins affiche :

```text
Aucun conteneur valide à nettoyer.
```

Le nettoyage utilise actuellement `sh`, y compris pour une exécution configurée avec `OS` différent de `Linux`.

## 6. Résultat attendu

Avec les six lignes présentes dans `test_variables.txt`, le pipeline doit afficher six tests réussis :

```text
5 + 10 = 15
3.5 + 7.2 = 10.7
-2 + 4 = 2
0 + 0 = 0
-3 + -7 = -10
1.1 + 2.2 = 3.3
```

Une exécution réussie se termine par la publication de l'image Docker Hub et par la suppression du conteneur temporaire.

## 7. Ajouter un cas de test

Pour ajouter un test, éditer [test_variables.txt](test_variables.txt) avec une nouvelle ligne :

```text
<arg1> <arg2> <résultat_attendu>
```

Exemple :

```text
4.5 2.5 7
```

Le pipeline lit automatiquement cette nouvelle ligne lors de la prochaine exécution.

Les valeurs doivent être séparées par des espaces et chaque ligne doit contenir exactement trois champs.

## 8. Limites et points d'attention

- Le pipeline est conçu principalement pour Linux. Les étapes `Run` et `post` utilisent `sh` même avec `OS` différent de `Linux`.
- `TEST_FILE_PATH` est une adresse absolue `/app/test_variables.txt`. Elle doit correspondre à l'emplacement réel du fichier sur l'agent Jenkins.
- `DOCKERHUB_USER` doit être définie comme variable d'environnement Jenkins globale.
- Le nom d'identifiant `dockerhub-credentials` doit être exactement celui attendu.
- La comparaison des tests utilise des nombres flottants. Une différence de précision peut provoquer un échec si les valeurs attendues ne correspondent pas au résultat arrondi par `sum.py`.
- Le pipeline ne définit pas de stratégie de versionnement autre que le tag `latest`.
- Le pipeline ne vérifie pas l'authentification Docker avant la phase de publication, hormis la commande `docker login`.

## 9. Dépannage

### `docker: command not found`

Docker n'est pas installé sur l'agent Jenkins ou l'utilisateur Jenkins ne peut pas l'exécuter.

### `permission denied while trying to connect to the Docker daemon`

Ajouter l'utilisateur Jenkins au groupe autorisé à utiliser Docker, puis redémarrer le service Jenkins ou l'agent.

### `No such file or directory: /app/test_variables.txt`

Le fichier de tests n'est pas disponible à l'emplacement déclaré. Ajuster `TEST_FILE_PATH` pour pointer vers le fichier du workspace.

### `No credentials found for dockerhub-credentials`

Créer dans Jenkins un identifiant **Username with password** avec cet identifiant exact.

### `DOCKERHUB_USER` est vide

Définir `DOCKERHUB_USER` comme variable d'environnement globale Jenkins.

### Le conteneur reste actif après le pipeline

Vérifier que `CONTAINER_ID` a bien été affecté dans l'étape `Run`, puis vérifier les logs de la section `post`. Sur Windows, adapter les commandes de nettoyage de `sh` vers `bat`.
