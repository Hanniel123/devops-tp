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

`TEST_FILE_PATH` vaut `test_variables.txt`. `readFile` résout ce chemin relativement au workspace Jenkins. Le fichier doit donc être présent à la racine du workspace après le checkout Git.

### 3.3. Identifiant Docker Hub dans Jenkins

L'étape `Deploy` attend un identifiant Jenkins de type **Username with password** dont l'ID est exactement :

```text
dockerhub-credentials
```

Pour le créer :

1. Ouvrir **Manage Jenkins**.
2. Ouvrir **Credentials**.
3. Choisir **System**.
4. Ouvrir **Global credentials (unrestricted)**.
5. Cliquer sur **Add Credentials**.
6. Configurer :
   - **Kind** : `Username with password`
   - **Scope** : `Global`
   - **Username** : votre nom d'utilisateur Docker Hub
   - **Password** : un **Personal Access Token (PAT)** Docker Hub
   - **ID** : `dockerhub-credentials`
   - **Description** : `Docker Hub credentials` ou une description équivalente
7. Cliquer sur **Create**.

Le champ **Password** doit contenir le PAT Docker Hub, pas le mot de passe du compte. Le PAT doit avoir une permission permettant la publication, généralement **Read & Write**.

L'ID est sensible à la casse et doit être exactement `dockerhub-credentials`. Le pipeline récupère ensuite les deux valeurs sous les noms `USER` et `PASS`.

> Ne placez jamais le PAT dans le `Jenkinsfile`, dans la documentation ou dans Git. Il doit rester dans le stockage des credentials Jenkins.

### 3.4. Variable globale `DOCKERHUB_USER`

Le pipeline attend également une variable d'environnement Jenkins globale nommée :

```text
DOCKERHUB_USER
```

Pour la créer :

1. Ouvrir **Manage Jenkins**.
2. Ouvrir **System**.
3. Dans **Global properties**, cocher **Environment variables**.
4. Cliquer sur **Add**.
5. Renseigner :
   - **Name** : `DOCKERHUB_USER`
   - **Value** : votre nom d'utilisateur Docker Hub, par exemple `josias123`
6. Sauvegarder.

Cette variable contient uniquement le nom d'utilisateur Docker Hub, pas le PAT. Avec la valeur suivante :

```text
DOCKERHUB_USER=josias123
```

Le pipeline publie :

```text
josias123/sum-python-app:latest
```

La variable doit être disponible pour le job Jenkins qui exécute le pipeline. Après l'avoir ajoutée, sauvegarder puis relancer le job.

### 3.5. Authentification Docker de l'utilisateur Jenkins

Les credentials Jenkins sont utilisés pendant l'étape `Deploy`. Toutefois, l'étape `Build` appelle directement `docker build` avant `withCredentials`. Docker utilise alors la configuration locale de l'utilisateur qui exécute Jenkins, généralement `jenkins`.

Si `docker build` renvoie une erreur telle que :

```text
401 Unauthorized: incorrect username or password
```

il faut vérifier la configuration Docker de cet utilisateur. Sur une machine Linux où Jenkins utilise l'utilisateur `jenkins`, exécuter :

```bash
sudo -u jenkins docker logout
sudo -u jenkins docker login -u VotreNomDockerHub
```

Lors de la demande du mot de passe, saisir le **PAT Docker Hub**.

Pour supprimer une ancienne authentification invalide, `docker logout` suffit parfois. Pour vérifier que l'utilisateur Jenkins peut récupérer l'image publique :

```bash
sudo -u jenkins docker pull python:3.13.0-alpine3.20
```

Cette connexion locale est distincte de l'identifiant Jenkins `dockerhub-credentials` :

- `docker login` exécuté comme utilisateur `jenkins` sert notamment à la phase `Build` ;
- `dockerhub-credentials` est utilisé par l'étape `Deploy` avec `withCredentials`.

Si l'image publique est récupérée sans authentification, il est également possible d'exécuter `docker logout` comme utilisateur `jenkins`, puis de relancer le pipeline.

## 4. Variables du pipeline

Les variables d'environnement définies dans `Jenkinsfile` sont :

| Variable | Valeur | Rôle |
|---|---|---|
| `IMAGE_NAME` | `sum-python-app` | Nom local de l'image Docker |
| `DIR_PATH` | `/app` | Répertoire de travail dans l'image |
| `SUM_PY_PATH` | `/app/sum.py` | Chemin du script dans le conteneur |
| `TEST_FILE_PATH` | `test_variables.txt` | Fichier de cas de test lu par Jenkins |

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

La sortie standard de cette commande est l'identifiant du conteneur. Jenkins le récupère avec `returnStdout`, le nettoie avec `trim()` et le mémorise dans la variable pipeline `containerId`.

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
docker exec <containerId> python3 /app/sum.py <argument1> <argument2>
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
docker stop <containerId>
docker rm <containerId>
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
- `TEST_FILE_PATH` est relatif au workspace Jenkins. Le fichier `test_variables.txt` doit être présent à la racine du dépôt récupéré.
- `DOCKERHUB_USER` doit être définie comme variable d'environnement Jenkins globale.
- Le nom d'identifiant `dockerhub-credentials` doit être exactement celui attendu.
- Les credentials Jenkins servent à l'étape `Deploy`, tandis que `docker build` utilise la configuration Docker locale de l'utilisateur Jenkins.
- La comparaison des tests utilise des nombres flottants. Une différence de précision peut provoquer un échec si les valeurs attendues ne correspondent pas au résultat arrondi par `sum.py`.
- Le pipeline ne définit pas de stratégie de versionnement autre que le tag `latest`.
- Le pipeline ne vérifie pas l'authentification Docker avant la phase de publication, hormis la commande `docker login`.

## 9. Dépannage

### `docker: command not found`

Docker n'est pas installé sur l'agent Jenkins ou l'utilisateur Jenkins ne peut pas l'exécuter.

### `permission denied while trying to connect to the Docker daemon`

Ajouter l'utilisateur Jenkins au groupe autorisé à utiliser Docker, puis redémarrer le service Jenkins ou l'agent.

### `No such file or directory: test_variables.txt`

Le fichier de tests n'est pas disponible dans le workspace. Vérifier que le checkout Git récupère bien `test_variables.txt` à la racine du dépôt, puis vérifier la valeur de `TEST_FILE_PATH`.

### `Could not find credentials entry with ID 'dockerhub-credentials'`

Créer dans **Manage Jenkins → Credentials → System → Global credentials** un identifiant **Username with password** avec l'ID exact `dockerhub-credentials`.

### `401 Unauthorized: incorrect username or password`

La configuration Docker locale de l'utilisateur Jenkins contient probablement un ancien identifiant invalide. Exécuter `docker logout` puis `docker login` comme utilisateur `jenkins`, en utilisant un PAT Docker Hub.

### `DOCKERHUB_USER` est vide

Définir `DOCKERHUB_USER` dans **Manage Jenkins → System → Global properties → Environment variables**.

### Le conteneur reste actif après le pipeline

Vérifier que `containerId` a bien été affecté dans l'étape `Run`, puis vérifier les logs de la section `post`. Sur Windows, adapter les commandes de nettoyage de `sh` vers `bat`.
