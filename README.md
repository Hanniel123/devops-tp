# Projet Final DevOps : Docker et Jenkins — Partie 1 (Docker)

Ce dépôt présente la **Partie 1** du projet DevOps (ECE MSc M1 - 2026/2027). L'objectif est de conteneuriser un script Python simple (`sum.py`) permettant d'additionner deux nombres passés en ligne de commande, puis de construire et d'exécuter l'image Docker correspondante.

---

## Structure du projet

```text
devops-tp/
├── Dockerfile       # Instructions de construction de l'image Docker
├── sum.py           # Script Python d'addition de deux nombres
└── README.md        # Documentation de la Partie 1
```

---

## 1. Présentation du script Python (`sum.py`)

Le script `sum.py` vérifie qu'il reçoit exactement deux arguments numériques via `sys.argv`, calcule leur somme en virgule flottante (`float`) et affiche le résultat :

```python
import sys

# Vérifier si deux arguments sont fournis
if len(sys.argv) != 3:
    print("Erreur: Deux arguments sont necessaires.")
    sys.exit(1)

# Interpréter les arguments
try:
    arg1 = float(sys.argv[1])
    arg2 = float(sys.argv[2])
except ValueError:
    print("Erreur: Les arguments doivent etre des nombres.")
    sys.exit(1)

# Calculer la somme
resultat = arg1 + arg2

# Afficher le résultat
print(resultat)
```

---

## 2. Création du `Dockerfile` (Question 1)

Le `Dockerfile` repose sur l'image officielle légère `python:3.13.0-alpine3.20`, copie `sum.py` dans le répertoire `/app` du conteneur et maintient ce dernier actif en arrière-plan afin de permettre de futures exécutions via `docker exec` (notamment lors de l'intégration avec Jenkins) :

```dockerfile
FROM python:3.13.0-alpine3.20

WORKDIR /app

COPY sum.py /app/sum.py

CMD ["tail", "-f", "/dev/null"]
```

> **Remarque importante sous Windows :** Le fichier doit impérativement être nommé `Dockerfile` **sans extension** (et non `Dockerfile.txt` ou `Dockerfile.yaml`).

---

## 3. Construction de l'image Docker (Question 2)

Depuis le répertoire contenant le `Dockerfile` et `sum.py`, exécuter la commande suivante pour construire et taguer l'image (`-t`) :

```bash
docker build -t sum-app:1.0 .
```

* `-t sum-app:1.0` : attribue le nom `sum-app` et le tag `1.0` à l'image.
* `.` : définit le répertoire courant comme contexte de build.

Pour vérifier que l'image a bien été créée :

```bash
docker images
```

---

## 4. Exécution du conteneur Docker (Question 3)

Pour lancer le conteneur de manière interactive (`-it`) en exécutant le script `sum.py` avec deux nombres en arguments :

```bash
docker run -it --rm sum-app:1.0 python /app/sum.py 4 6
```

### Sortie attendue :

```text
10.0
```

* `-it` : exécute le conteneur en mode interactif avec allocation d'un terminal.
* `--rm` : supprime automatiquement le conteneur une fois l'exécution terminée.
* `python /app/sum.py 4 6` : surcharge la commande par défaut (`CMD`) pour lancer le calcul directement avec les arguments `4` et `6`.
