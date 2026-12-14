import sys
# Vér i f i e r si deux arg um ent s sont fou rn is
if len ( sys. argv) != 3:
    print( "Erreur: Deux arguments sont necessaires.")
    sys.exit(1)
# Interprter les arguments
try:
    arg1 = float( sys. argv [1])
    arg2 = float( sys. argv [2])
except ValueError:
    print( "Erreur: Les arguments doivent etre des nombres.")
    sys.exit(1)
# Ca lcu ler la somme
resultat = arg1 + arg2
# Afficher le rsultat
print(resultat)