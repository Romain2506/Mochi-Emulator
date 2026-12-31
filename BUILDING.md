# Compiler Mochi sous Windows

Depuis la racine du dépôt, utiliser PowerShell 7.2 ou supérieur, Git et GitHub CLI déjà authentifié (`gh auth status`). Le script ne lance aucun installateur. Le mode local utilise les fichiers déjà présents. Une compilation produit néanmoins des fichiers dans les caches Gradle et les dossiers build.

## Choisir une machine

```powershell
./build.ps1 Probe
./build.ps1 Auto
./build.ps1 Local
./build.ps1 GitHub
```

Choisir une seule commande de compilation. Probe ne fait que mesurer. Auto préfère le PC si au moins 2,6 Gio de RAM et 6 Gio sur le disque du dépôt sont libres et si le CPU est sous 85 %. Ce sont des seuils prudents pour un N100, pas une garantie. Local refuse le démarrage sous ces seuils. Un verrou par dépôt, la recherche de lanceurs Java et le contrôle des runs Android CI réduisent le risque de chevauchement. Même Local consulte GitHub. Un lancement externe depuis Android Studio ou une autre machine reste possible.

Le script attend Gradle 8.10.2 dans le cache du wrapper, Java 17 ou 21, le SDK 35 configuré dans local.properties, le NDK 26.1.10909125, CMake 3.22.1, les dépendances en cache et les sources natives des trois cœurs. Il utilise `--offline`, sans téléchargement automatique du SDK. Aucun script de récupération des cœurs ne tourne sur le PC. GitHub utilise download_cores.sh dans un checkout éphémère. Ne pas exécuter ce script sur un dossier de travail, il nettoie des répertoires.

Gradle utilise un worker, 1536 Mio de tas JVM et Kotlin dans le même processus. Le script échantillonne les ressources toutes les 15 secondes dans `.gradle/local-*.log.metrics`. Il attend la fin de Gradle sans tuer de processus. Auto bascule si les ressources manquent avant lancement, si Gradle est absent ou si le journal signale un manque de mémoire, de disque ou de dépendances en cache. Les échecs ambigus demandent un diagnostic. Après un patch non publié, le relais est bloqué.

## Git et GitHub Actions

Travailler sur une branche dédiée. Examiner les fichiers et les changements indexés avant chaque commit. Ne jamais ajouter de clés, de fichiers locaux ni de secrets. Les branches protégées passent par une pull request. Exemple pour une nouvelle branche après revue des modifications.

```powershell
git status -sb
git diff --cached --check
git diff --cached
git push -u origin HEAD
./build.ps1 GitHub
```

Le relais exige un arbre propre et un HEAD identique à la branche distante. Il ne pousse rien. Un run déjà présent sur ce SHA est réutilisé. Après diagnostic uniquement, `./build.ps1 GitHub -Retry` autorise un nouvel essai. Pour un lancement manuel sans les garde-fous du script, utiliser `gh workflow run android.yml --ref (git branch --show-current) -f build_type=debug`. Remplacer debug par release pour ajouter l’APK release et le bundle non signés.

Le workflow android.yml s’exécute sur les PR vers main et les push sur main. Une branche de travail n’entraîne aucun build automatique avant la PR. GitHub sérialise les runs du dépôt dans le groupe mochi-android. Le workflow dupliqué sur une autre branche avant fusion peut encore utiliser son ancienne configuration.

Le build lance assembleDebug, test et lint dans une seule invocation Gradle. Les builds ordinaires gardent lintRelease et les tests. La commande de publication manuelle ajoute assembleRelease et bundleRelease. Les sources des cœurs sont mises en cache sur GitHub en fonction des révisions de download_cores.sh. Une absence du cache entraîne leur récupération sur la machine GitHub. CodeQL analyse Java/Kotlin et C/C++. OWASP dependencyCheckAggregate doit récupérer ses données et bloque à partir de CVSS 7. Les indisponibilités de la NVD peuvent faire échouer le contrôle. Aucun secret de signature ne passe par Gradle. Seul un job isolé après les tests Android peut signer une mise à jour.

## Diagnostic et livraison

```powershell
./build.ps1 Status
./build.ps1 Logs
./build.ps1 Diagnose -Log .gradle/compile.log
gh run list -w android.yml -L 5
gh run view 123456 --log-failed
gh run view 123456 --log --job 987654
```

Sans identifiant, Status, Logs et Download choisissent le dernier run Android CI du dépôt, toutes branches confondues. Ajouter `-RunId 123456` pour cibler un run. Remplacer les nombres par les identifiants réels du run et du job. Les logs complets sont disponibles en fin de job dans `.gradle/run-<id>.log`. Les catégories code, resources, environment et unknown sont indicatives. Vérifier la première cause et les lignes fichier, ligne et colonne. Ne pas publier de journal brut sans revue.

L’APK local est dans `app/build/outputs/apk/debug/`. Sur GitHub ouvrir le run et choisir Artifacts. L’artefact temporaire signing-input contient les paquets avant signature pendant un jour. Les bibliothèques natives sont déjà intégrées aux APK. mochi-reports contient les rapports de tests, lint et le journal Gradle. mochi-dependencies contient le diagnostic OWASP. Les rapports restent 14 jours. Un paquet peut provenir d’un run dont certains contrôles ont échoué.

Téléchargement facultatif, uniquement si l’espace disque le permet.

```powershell
./build.ps1 Apk -RunId 123456  # lien de téléchargement direct et empreinte
./build.ps1 Download -RunId 123456  # ensemble des artefacts
gh run download 123456 -n mochi-reports -D output/123456/reports
```

## Corrections locales facultatives

`./build.ps1 Local -Repairs 2` utilise Codex CLI déjà installé et authentifié sur une branche propre fix/ ou build/. Le journal et le code peuvent être traités par le service Codex. Réserver ce mode aux dépôts de confiance. La valeur par défaut est zéro et le maximum est trois. Seuls les échecs classés code lancent une tentative. Le script limite les chemins acceptés aux sources principales suivies, contrôle le diff et relance Gradle. Les modifications restent à examiner si la validation échoue. La détection de secrets est heuristique. Vérifier le commit avant tout push. GitHub Actions reste en lecture seule sur le code et ne corrige pas directement les PR. Les analyses de sécurité restent requises sur GitHub après un succès local.

## Jouer sur Android

Pour les mises à jour de test, prendre **Mochi-debug.apk** dans le résumé GitHub Actions. Le fichier est proposé sans ZIP. Le paquet intermédiaire debug.input sert exclusivement à la signature. Le test Android installe une application minimale avec une version inférieure et la clé temporaire du runner, puis remplace cette application avec adb install -r et vérifie la conservation des données. La clé permanente est vérifiée séparément à la signature. Désinstaller efface les sauvegardes et les copies locales.

1. Appuyer sur **Importer des ROM** et sélectionner un ou plusieurs documents de confiance que tu as le droit d’utiliser. Formats acceptés GB et GBC (8 Mio), GBA (32 Mio), NDS (512 Mio, expérimental). Une archive ZIP doit contenir le jeu en premier fichier. Les en-têtes sont vérifiés. Certains homebrews sans somme de contrôle valide sont refusés. Laisser au moins 64 Mio libres après la copie.
2. Appuyer sur une carte pour jouer. La loupe filtre les titres et les extensions. Le cœur marque les favoris. La roue dentée permet de choisir français ou anglais, volume, vibrations, compteur FPS et thème. La langue des jeux dépend de leur contenu.
3. En jeu, maintenir les touches à l’écran et les combiner avec plusieurs doigts. Le bouton Menu regroupe la pause, le son et la sortie. Deux appuis sur Retour en moins de 1,6 seconde depuis le jeu permettent de quitter. Les sauvegardes rapides sont disponibles en solo hors ligne sur GB, GBC, GBA et DS. Utiliser aussi les sauvegardes du jeu. La mémoire de la cartouche est recopiée périodiquement et à la fermeture normale.
4. Pour deux joueurs sur le même appareil, toucher l’icône des deux personnes, choisir deux cartouches GB ou GBC compatibles puis sélectionner le mode câble dans les jeux. Il est possible de sélectionner le même jeu deux fois. La deuxième copie a alors une sauvegarde séparée. Seule la première console émet le son. Ce mode fonctionne sans réseau.

La CI exécute les tests unitaires des en-têtes et construit aussi avec :app:assembleDebugAndroidTest. Sur son appareil virtuel jetable, elle lance le script .github/check-startup.sh et garde les captures, le journal des crashs et instrumentation.txt dans mochi-startup. Les programmes de diagnostic sont générés en mémoire par CartridgeTest. Ils ne sont pas inclus dans le jeu de fichiers de l’application. Les résultats ne garantissent pas la compatibilité avec tous les jeux, notamment DS, ni la qualité sonore sur un téléphone donné.

Le script download_cores.sh prépare uniquement de nouveaux dossiers aux révisions fixées. Il refuse de remplacer une ancienne copie sans métadonnées Git. Ne pas le lancer pour compiler hors ligne avec des sources déjà présentes.

### Entre deux appareils

- **GB, GBC ou GBA** — dans **Deux joueurs**, sélectionner **Deux téléphones**, puis un jeu compatible sur chaque appareil. Pour la GBA, choisir un jeu prenant en charge le câble multijoueur à deux cartouches (SIO Multi, sans adaptateur sans fil). Chacun garde sa ROM et sa sauvegarde. Sur le premier téléphone, choisir **Héberger**. Sur le second, choisir **Rejoindre**. Dans les deux jeux, entrer ensuite dans le menu câble. Éviter la pause ou le passage en arrière-plan pendant les échanges.
- **Bluetooth** — associer les appareils dans les réglages Android au préalable. Autoriser la connexion quand Mochi la demande puis sélectionner le partenaire de chaque côté.
- **Réseau** — pour deux joueurs éloignés, utiliser une adresse joignable par les deux appareils, par exemple via un réseau privé commun. Le premier affiche ses adresses IPv4 et un code temporaire. Partager en privé l’adresse adaptée et le code. Le second les saisit dans Mochi. Le port utilisé est TCP 41762. Cette liaison TLS directe ne fournit aucun relais pour franchir un NAT. Une adresse Wi-Fi locale ne fonctionne généralement pas depuis une autre maison. Les transferts dépendent de la latence. Fermer puis recréer une partie pour générer un nouveau code.
- **DS** — dans **Paramètres**, activer **Nintendo DS · Wiimmfi (Kaeru WFC)** avant de démarrer un jeu DS compatible avec Nintendo Wi-Fi Connection. Le point d’accès virtuel melonDS propose le DNS Kaeru WFC par DHCP. La configuration reste dans le dossier privé. Le réseau est désactivé par défaut pour les jeux DS. Activer cette option permet à la ROM de contacter des services Internet tiers, qui peuvent recevoir ton adresse IP et des identifiants de jeu. Consulter [Kaeru WFC](https://kaeru.world/projects/wfc) pour les informations de connexion. Les fonctions de communication DS de proximité et le mode DSi ne sont pas inclus.

Ces modes sont expérimentaux. La CI teste un échange TLS en boucle locale et des programmes de diagnostic. Elle ne peut pas valider une partie entre deux téléphones distants, un appairage Bluetooth ou une partie sur Wiimmfi. Les sources réseau natives ajoutées pour la DS sont téléchargées sur le runner GitHub par download_cores.sh. Le mode Auto bascule sur GitHub si ces sources manquent en local.

## Signature stable et mises à jour

Rester sur le même canal et installer le nouvel APK par-dessus le précédent. Android exige le même identifiant et la même signature. Le numéro interne reprend GITHUB_RUN_NUMBER, croissant pour android.yml. Conserver ce workflow et ne jamais remettre le compteur à zéro lors de sa migration.

| Canal | Identifiant Android | Artefact | Environnement GitHub |
| --- | --- | --- | --- |
| Test | com.mochi.emulator.debug | Mochi-debug.apk | mochi-signing |
| Publication | com.mochi.emulator | Mochi-release.apk | mochi-release |

La signature de test exige la compilation, les tests Android et la vérification des moteurs. Un échec OWASP reste visible et bloque la publication. La signature de publication exige une vérification CI réussie sur main et une demande manuelle de build release sur main. Les pull requests ne signent aucun paquet. Les jobs de signature n’exécutent ni les scripts du dépôt ni Gradle. Chaque artefact signé contient le certificat public décrit dans certificate.txt. Vérifier l’empreinte avec apksigner verify --print-certs et la variable MOCHI_CERT_SHA256 de l’environnement GitHub avant distribution.

Les deux environnements détiennent chacun MOCHI_STORE_BASE64 et MOCHI_STORE_PASSWORD sous forme de secrets. Ne jamais les imprimer ni les placer dans le dépôt. La sauvegarde Windows figure dans le dossier .android/mochi du profil utilisateur, en dehors du dépôt. Les fichiers .p12 et .dpapi vont par paire. La protection DPAPI dépend du compte Windows actuel. Avant une réinstallation de Windows, prévoir une sauvegarde indépendante dans un coffre sécurisé. GitHub ne permet pas de relire la valeur des secrets. Ne pas régénérer les clés pour installer une mise à jour.

Un ancien APK signé avec une clé temporaire différente ne peut pas être remplacé directement par un APK du même canal. En cas de refus Android, conserver l’installation existante tant que les données utiles ne sont pas sauvegardées.

## Bibliothèque et menu de jeu

Le bouton dossier ouvre le sélecteur Android. Mochi parcourt au maximum 10 000 entrées avec les sous-dossiers. Les ROM sont copiées dans la mémoire privée et identifiées par leur contenu. Une nouvelle sélection retrouve les jeux ajoutés. Les images JPG, PNG ou WebP portant le même nom que la ROM servent de jaquettes. Le bouton photo de chaque carte permet de choisir une image manuellement. Sans jaquette, une ROM DS peut afficher son icône intégrée.

Le bouton Menu en bas ou Retour sur le téléphone ouvre les commandes de jeu. Le menu suspend le jeu local. En mode connecté, ouvrir le menu laisse la partie tourner. Le volume et le mode muet se règlent pour la session. Le titre, la console et la jaquette apparaissent dans le menu. Le bouton « Modifier les commandes » permet de régler la taille (80 à 120 %), l’opacité, la couleur des touches A/B et leur inversion. Les raccourcis facultatifs de vitesse ×2 et capture apparaissent à gauche du menu, ceux de sauvegarde rapide et pause à droite. Les réglages sont conservés par console. « Réinitialiser » restaure les commandes de cette console. Le bouton Capture enregistre un PNG des écrans du jeu dans le dossier configuré ou avec le sélecteur de fichiers Android.

Hors ligne en solo, la sauvegarde rapide utilise quatre emplacements par jeu. La sélection est mémorisée et sert au raccourci de sauvegarde. Chaque nouvel état conserve son image PNG, écran supérieur uniquement pour la DS. Chaque instantané et sa miniature sont copiés vers Saves dès que le dossier partagé est configuré. La corbeille demande confirmation pour supprimer un emplacement et sa copie synchronisée. La vitesse ×2 dépend de la capacité du téléphone et accélère le son. Les codes sont limités à 128 lignes sur DS et 32 sur les autres consoles et aux formats simples suivants. Effacer puis appliquer désactive les écritures futures. Les effets déjà inscrits par le jeu peuvent rester dans sa sauvegarde. Avant d'appliquer un code, Mochi enregistre un marqueur privé associé à cette sauvegarde. Ce marqueur reste même après avoir effacé les codes ou rechargé un état. Wiimmfi est bloqué pour toute sauvegarde marquée (ou si l'historique est inaccessible) ; le jeu reste disponible hors ligne. Les codes sont bloqués dans le moteur lorsque le mode en ligne est demandé. L'historique ne permet pas de détecter les modifications faites avant cette version ni hors de Mochi.

- GB / GBC — GameShark de type 01.
- GBA — CodeBreaker, écritures directes 32 ou 82 en mémoire de travail externe.
- DS — Action Replay, écritures directes 02, 12 et 22 dans les 4 Mio de RAM principale, égalité 52 sans imbrication, blocs E2 alignés de 4 à 1024 octets et fin D2. Un code doit correspondre à la version et à la région de la ROM.

Le mode DS utilise un interpréteur optimisé et le moteur 3D logiciel sur un fil séparé. Pour comparer les performances, activer les FPS et utiliser la même scène, le même appareil, la même orientation et la vitesse normale.

## Accueil, bibliothèque et profil DS

Accueil, Jeux, Thèmes et Paramètres se partagent la navigation. Sur une fenêtre large, la navigation passe sur le côté. Les jeux se filtrent par console et s’affichent en liste ou en grille. Les thèmes clair, sombre, système et OLED disposent d’accents réglables.

**Accueil → Importer** ouvre les fichiers Android. **Jeux** permet aussi de choisir un dossier. Les jeux installés restent dans la bibliothèque. **Paramètres → Bibliothèque** règle le tri, la grille et les sections de la page principale. **Menu en jeu** règle les aperçus, le volume et la confirmation de sortie.

Les jaquettes GBA utilisent le code de cartouche à partir de 0xAC. Pour régénérer la table locale depuis les métadonnées publiques de Libretro et No-Intro, lancer « pwsh -File update-gba-covers.ps1 ». Les images viennent du dépôt libretro-thumbnails puis du serveur de miniatures en secours. La recherche manuelle par titre reste disponible pour les variantes.

Dans **Thèmes**, sélectionne un modèle, choisis tous les jeux, une console ou une ROM, puis touche **Appliquer**. Les options spécifiques au jeu sont prioritaires. Le crayon crée une variante. L’import accepte des images PNG, JPEG ou WebP, les archives Mochi contenant `skin.json` et éventuellement `background.png`, ainsi que les fonds PNG de certaines archives Delta. Les coordonnées tactiles et les PDF Delta ne sont pas importés. Les créations sont copiées vers **Themes** si le dossier partagé est configuré. L’export manuel produit un fichier **.mochiskin**.

Dans le menu multijoueur DS, **Actualiser** recherche la colonne Online de la table publique Wiimmfi. Si le site demande une validation, **Joueurs Wiimmfi** ouvre la page officielle dans le navigateur. Les cookies restent dans le navigateur.

Paramètres → Profil Nintendo DS modifie le pseudo, la date d’anniversaire, la couleur, la langue et le message du firmware généré par melonDS à la prochaine ouverture d’un jeu. Codes de triche permet de gérer les groupes par ROM. Leur activation reste dans le menu en jeu.

## Commandes, stockage et réseau

- En portrait solo, régler la taille de l’écran et les hauteurs de l’image et des commandes. La position des touches se règle dans l’espace restant. La rangée Start et Select peut passer en bas avec L et R. Les FPS comptent les présentations de l’écran principal même en ×2.
- **Modifier les commandes → Cette ROM** crée un profil à partir du profil partagé lors de sa première utilisation. Revenir à **Tous** conserve le profil personnel. La copie vers le profil partagé exige une confirmation et ne modifie pas les profils personnels des autres jeux. Le partage concerne une seule console et une seule orientation.
- **Raccourcis en bas de l’écran** permet de choisir les actions visibles, de les agrandir et de modifier leur ordre avec les flèches. « Charger la plus récente » compare les quatre instantanés et l’auto-save du jeu actuel. Le bouton Charger du menu garde l’emplacement sélectionné. Ramener le volume à zéro coupe le son.
- **Multijoueur** est accessible dans le menu en jeu. L’autorisation générale ouvre l’accès aux réglages par ROM. Sur DS, activer aussi Wiimmfi et relancer le jeu. Les liaisons GB, GBC et GBA démarrent depuis la bibliothèque.
- **Mochi Emulator/Parametres** contient une copie JSON mise à jour automatiquement après autorisation du dossier. Les autorisations Android, les chemins privés et les identifiants réseau sont exclus. Cette version ne restaure pas le JSON automatiquement.
- **Touches visibles** masque ou réaffiche les entrées individuellement. **Tout réafficher** conserve les tailles et positions. Dans le placement, sélectionner une touche puis l’œil barré pour la masquer et valider avec la coche. Le menu reste disponible.
- **Modifier les commandes → Placer les touches** permet de faire glisser une touche, de changer sa taille avec − et + puis de valider avec la coche. La croix se déplace en bloc. Le survol est libre. Une touche rouge revient à sa position si elle recouvre une autre au relâchement. En paysage, les touches restent dans leur zone latérale. La disposition est spécifique à chaque console et orientation. Les vibrations légères et normales suivent le réglage général du téléphone. S+S signifie Start + Select.
- **Gérer les sauvegardes** affiche la date et les emplacements. L’auto-save solo hors ligne intervient après une première interaction, toutes les deux minutes de jeu, au passage en arrière-plan et à la fermeture normale. Sa reprise est manuelle. Le jeu continue à gérer sa mémoire de cartouche séparément. Importer le bon fichier .sav conserve une copie privée de la sauvegarde précédente et ferme la partie. Le format brut ne garantit pas que le fichier provient du bon jeu. Un import DS bloque Wiimmfi pour cette sauvegarde.
- Au premier lancement ou dans **Paramètres → Choisir le dossier**, créer « Mochi Emulator » à la racine avec Fichiers puis sélectionner ce dossier, ou choisir Documents comme parent. La racine elle-même ne peut pas être accordée sous Android 11 et suivants. Les sauvegardes privées existantes et nouvelles sont copiées vers Saves. Les copies suivent la version locale, sans restauration automatique. Mochi Emulator contient ROMs, Saves et Captures. Sélectionner le bouton dossier puis Mochi Emulator / ROMs pour réexaminer les jeux. Les exports .sav et captures sont des copies. Conserver les originaux.
- **Jaquettes automatiques** compare les noms localement avec le catalogue Libretro conservé sept jours en cache. Seules les images manquantes sont demandées, sans envoyer les fichiers ROM. Désactivation possible dans Paramètres. Vérifier la région du titre. Le choix de fichier local reste disponible.
- **Codes de triche** importe des fichiers texte de codes bruts. Donner un nom à un groupe, cocher les codes voulus et appliquer. Le catalogue est conservé par jeu, l’activation reste propre à la session.
- **Multijoueur** propose le câble, les choix par jeu et un guide indicatif à partir des informations fournies. Consulter les statistiques sur Wiimmfi dans le navigateur. Aucune liste nominative n’est synchronisée en arrière-plan.
- **Moteurs** mGBA pour GB, GBC et GBA, liaisons expérimentales, melonDS pour DS. Une copie .before-mgba protège une sauvegarde GB/GBC existante lors du premier chargement. Les anciens états rapides Gambatte ne sont pas convertis. Le contrôle Android utilise deux cartouches de diagnostic pour la liaison GB. Les échanges entre téléphones restent à tester sur appareils physiques.

**Bibliothèque et temps de jeu** — La fiche accessible par les trois points retire sur confirmation uniquement la copie privée du jeu. Réimporter le même fichier retrouve son identifiant et ses sauvegardes. Le temps est mesuré pendant les sessions actives à partir de cette version. Il est enregistré toutes les quinze secondes, à la pause et en sortie. La suppression des captures dans la galerie modifie le dossier Captures choisi par le joueur.

**Thèmes** — Toucher un thème affiche son aperçu. Choisir la cible puis Appliquer. Une règle de jeu est prioritaire sur la console puis le choix global. Le crayon ouvre la création de variantes.
