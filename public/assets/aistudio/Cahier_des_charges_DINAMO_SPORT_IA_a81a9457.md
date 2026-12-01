# Cahier des charges fonctionnel et technique
## DINAMO SPORT — Application de gestion e-commerce Android et iOS

**Version :** 1.0 — 28 novembre 2026  
**Statut :** Spécification de référence pour une IA de développement  
**Langue de l’application :** Français  
**Plateformes :** Android et iOS  
**Utilisateurs initiaux :** 2 associés, droits identiques  
**Mode de fonctionnement :** connecté, synchronisé dans le cloud ; le mode hors ligne n’est pas requis.

---

# 1. Mission du projet

Développer une véritable application mobile de gestion pour DINAMO SPORT, activité e-commerce en Algérie, afin de remplacer le suivi actuellement réalisé dans Google Sheets.

L’application doit être réellement utilisable en production. Elle ne doit pas être une simple maquette, une démonstration visuelle ou un tableur reproduit à l’identique.

Elle doit disposer :
- d’une base de données relationnelle persistante ;
- d’une authentification sécurisée ;
- d’une synchronisation cloud entre les appareils ;
- de formulaires et de workflows opérationnels ;
- de calculs fiables côté serveur ou dans une couche métier testée ;
- d’un historique des opérations importantes ;
- d’une interface mobile moderne, rapide et simple à utiliser.

**Objectif prioritaire :** saisir et suivre les commandes rapidement, puis centraliser clients, produits, variantes, stocks, transporteurs, fournisseurs et finances dans un seul outil.

# 2. Contexte métier

DINAMO SPORT vend des produits physiques, notamment des articles sportifs et des produits destinés aux enfants. Les ventes proviennent notamment de Facebook et Instagram Ads. Les commandes sont actuellement reçues et confirmées par messages, puis suivies dans un tableur.

L’application doit permettre de suivre le cycle d’une commande depuis sa création jusqu’à sa livraison, son annulation ou son retour, ainsi que les conséquences sur le stock et les finances.

Les montants sont exprimés en dinars algériens (DA). Les coordonnées doivent accepter les formats téléphoniques utilisés en Algérie. Les wilayas doivent être sélectionnables dans une liste administrable.

# 3. Contraintes et décisions déjà confirmées

Les exigences suivantes sont considérées comme validées :

1. Application Android et iPhone.
2. Interface en français.
3. Design moderne, clair et adapté au mobile.
4. Deux associés avec des comptes personnels et des droits identiques au départ.
5. Les deux associés doivent voir les mêmes données et pouvoir gérer l’application.
6. Le mode hors ligne n’est pas nécessaire.
7. Création d’une commande sur un seul écran.
8. Une commande peut contenir plusieurs lignes de produits.
9. Les totaux sont calculés automatiquement.
10. Les prix et variantes du catalogue doivent être modifiables.
11. Une modification ultérieure du catalogue ne doit jamais modifier le prix historique d’une ancienne commande.
12. Gestion du stock au niveau de chaque variante (taille, couleur, pointure ou autre attribut).
13. Alertes de stock faible automatiques, avec seuil personnalisable.
14. Gestion de plusieurs transporteurs.
15. Chaque transporteur possède sa fiche et ses tarifs, notamment selon le mode de livraison et la wilaya.
16. Gestion des fournisseurs et de l’historique des achats.
17. Gestion des clients avec une fiche complète et une vue simplifiée.
18. Gestion des comptes personnels des deux associés : avances, remboursements et soldes.
19. Les avances et remboursements entre associés doivent rester distincts du partage des bénéfices.
20. La répartition des bénéfices entre les deux associés est de 50 % / 50 %.

Tout élément non décidé explicitement doit être conçu de façon configurable ou marqué « À valider ». Ne pas inventer une règle métier définitive.

# 4. Analyse du tableur actuel à reprendre

Le fichier fourni `Dinamo_Sport_Suivi_Commandes_v4.xlsx` contient les feuilles suivantes :

## 4.1 Feuille « Commandes »

Colonnes présentes :
- N° commande
- Date
- Nom du client
- Instagram
- Téléphone
- Wilaya
- Adresse
- Mode de livraison
- Frais livraison (DA)
- Statut
- Total à payer (DA)
- Notes
- Total automatique (colonne de contrôle)

Le total automatique actuel correspond à la somme des lignes d’articles, à laquelle s’ajoutent les frais de livraison. Le total visible peut être modifié manuellement, par exemple pour appliquer une réduction. Le bilan hebdomadaire utilise le total visible après modification.

## 4.2 Feuille « Articles commande »

Colonnes présentes :
- N° commande
- Produit
- Taille / pointure
- Couleur
- Quantité
- Prix unitaire automatique (DA)
- Total ligne automatique (DA)
- Notes

Une commande peut avoir plusieurs lignes. Chaque ligne est rattachée à un numéro de commande.

## 4.3 Feuille « Catalogue »

Colonnes présentes :
- Référence
- Produit
- Type
- Tailles / pointures
- Couleurs
- Composition / règle

Exemples actuellement présents :
- Robe de ballet
- Ballerines
- PROCOMBAT — T-shirt + fuseau
- BOX FOOT

Ces exemples servent à comprendre la structure. Le catalogue doit être entièrement administrable et ne doit pas être limité à ces quatre produits.

## 4.4 Feuille « Variantes »

Colonnes présentes :
- Référence variante
- Produit
- Taille / pointure
- Couleur
- Actif ?
- Prix de vente normal (DA)
- Prix d’achat (DA)
- Stock

Le prix d’une ligne de commande est actuellement retrouvé à partir du produit, de la taille et de la couleur.

## 4.5 Feuille « Bilan hebdomadaire »

Le tableur permet de choisir une date de début de semaine et calcule :
- la date de fin de semaine ;
- le total des commandes sur la période ;
- les frais de livraison inclus dans les totaux.

Le calcul s’appuie sur le montant visible de chaque commande, y compris une éventuelle modification manuelle.

## 4.6 Statuts et modes de livraison actuellement présents

Statuts :
- Nouvelle
- À confirmer
- Confirmée
- En préparation
- Expédiée
- Livrée
- Annulée
- Retour

Modes de livraison :
- Domicile
- Bureau
- Main propre
- Autre

Ces valeurs doivent être reprises initialement. Prévoir leur administration ultérieure sans casser l’historique.

# 5. Modules fonctionnels

## 5.1 Tableau de bord

Créer un écran d’accueil synthétique avec :
- nombre de nouvelles commandes ;
- commandes à confirmer ;
- commandes en préparation ;
- commandes expédiées ;
- commandes livrées ;
- commandes annulées et retours ;
- chiffre d’affaires sur une période sélectionnable ;
- montant des frais de livraison ;
- dépenses enregistrées ;
- indicateurs de stock faible ;
- activité récente.

Filtres temporels : aujourd’hui, cette semaine, ce mois, période personnalisée.

Ne pas confondre chiffre d’affaires commandé et chiffre d’affaires réellement encaissé. Les indicateurs doivent préciser leur définition. Les commandes annulées et retours ne doivent pas être comptabilisés comme ventes livrées sans règle explicite.

## 5.2 Commandes

### Création sur un seul écran

La création d’une commande doit se faire sur un seul écran mobile, sans imposer de navigation entre plusieurs pages.

Informations client :
- client existant sélectionnable ;
- possibilité de créer un client pendant la saisie ;
- nom ;
- téléphone ;
- compte Instagram ou identifiant social, facultatif ;
- wilaya ;
- adresse ;
- notes.

Informations de livraison :
- transporteur ;
- mode de livraison : domicile, bureau, main propre ou autre ;
- frais de livraison proposés automatiquement selon le transporteur, le mode et la wilaya ;
- possibilité de modifier les frais pour une commande particulière ;
- suivi ou référence transporteur, si disponible.

Articles :
- ajout d’une ou plusieurs lignes ;
- sélection du produit ;
- sélection de la variante disponible (taille, couleur, pointure, etc.) ;
- quantité ;
- prix unitaire proposé depuis le catalogue ;
- modification exceptionnelle du prix sur la commande avec conservation du prix réellement appliqué ;
- remise éventuelle ;
- note par ligne si nécessaire.

Récapitulatif :
- sous-total des articles ;
- remise ;
- frais de livraison ;
- total à payer ;
- notes générales ;
- statut initial.

### Règles de calcul

Le calcul doit être centralisé et cohérent :

`Total articles = somme(prix unitaire enregistré sur la ligne × quantité)`

`Total à payer = total articles - remise + frais de livraison`

Le système doit conserver :
- le prix catalogue au moment de la commande ;
- le prix réellement appliqué ;
- la remise ;
- les frais de livraison appliqués ;
- le total final ;
- l’identité de l’utilisateur ayant effectué une modification ;
- la date de modification.

Une modification du prix dans le catalogue ne doit jamais modifier les commandes existantes.

Prévoir une modification manuelle du total uniquement si elle est accompagnée d’une raison ou d’une trace explicite. Préférer une remise ou un ajustement identifié plutôt qu’un écrasement silencieux du total.

### Gestion et suivi

La liste des commandes doit permettre :
- recherche par numéro, client ou téléphone ;
- filtres par statut, date, wilaya, transporteur et mode de livraison ;
- tri par date et montant ;
- ouverture de la fiche détaillée ;
- modification d’une commande ;
- changement de statut ;
- consultation de l’historique des changements ;
- duplication éventuelle d’une commande, en créant un nouvel identifiant.

Chaque commande possède un identifiant unique généré par l’application.

### Historique des statuts

Conserver chaque transition de statut avec :
- ancien statut ;
- nouveau statut ;
- date et heure ;
- utilisateur ;
- commentaire facultatif.

Les transitions doivent être contrôlées. Une commande livrée puis retournée doit conserver son historique ; ne pas effacer les étapes précédentes.

## 5.3 Clients

Deux niveaux d’affichage sont requis.

### Vue simplifiée

Pour consulter rapidement :
- nom ;
- téléphone ;
- wilaya ;
- nombre de commandes ;
- dernière commande ;
- statut ou résumé récent.

### Fiche client complète

Afficher :
- identité et coordonnées ;
- téléphone ;
- Instagram ou identifiant social ;
- wilaya ;
- adresse(s) ;
- notes ;
- historique de toutes les commandes ;
- commandes livrées ;
- commandes annulées ou refusées ;
- retours ;
- total dépensé sur les commandes effectivement retenues comme ventes ;
- date de première et dernière commande.

Les commandes doivent être reliées à un enregistrement client unique. Éviter les doublons en proposant une détection par numéro de téléphone normalisé. Ne pas fusionner automatiquement deux clients sans confirmation.

Permettre de corriger les coordonnées sans modifier les informations historiques de livraison d’une ancienne commande.

## 5.4 Catalogue produits et variantes

### Produits

Chaque produit doit comporter :
- nom ;
- référence/SKU ;
- description facultative ;
- type ou catégorie ;
- statut actif/inactif ;
- images facultatives ;
- notes ;
- liste de variantes.

### Variantes

Une variante représente une déclinaison vendable d’un produit. Elle peut comporter :
- référence unique ;
- taille ou pointure ;
- couleur ;
- attributs supplémentaires configurables ;
- prix de vente ;
- prix d’achat/coût ;
- stock disponible ;
- seuil d’alerte ;
- statut actif/inactif.

Ne pas imposer que tous les produits possèdent taille et couleur : les attributs doivent être adaptables au produit.

Désactiver une variante ne doit pas supprimer les anciennes commandes qui l’utilisent.

## 5.5 Gestion des stocks

Le stock est géré par variante, pas uniquement au niveau du produit.

Fonctions :
- consulter le stock de chaque variante ;
- ajouter ou retirer une quantité ;
- enregistrer une entrée de stock ;
- enregistrer une sortie ou correction ;
- consulter l’historique des mouvements ;
- associer une entrée à un achat fournisseur ;
- alerte automatique lorsque le stock atteint le seuil défini ;
- seuil d’alerte configurable pour chaque variante ;
- vue globale des produits en rupture ou en stock faible.

Chaque mouvement doit contenir :
- variante ;
- quantité positive ou négative ;
- type de mouvement ;
- date ;
- utilisateur ;
- motif ;
- référence liée (commande, achat ou ajustement), si applicable.

**Règle à valider avant développement :** à quel statut le stock est-il réservé ou déduit ? Proposition : réserver à la confirmation ou à la préparation, puis finaliser la sortie à l’expédition ; libérer la réservation en cas d’annulation. Cette règle doit être validée avec le métier et testée pour éviter les doubles déductions.

Prévoir une protection contre le stock négatif, avec comportement configurable et explicite.

## 5.6 Transporteurs et livraisons

L’application doit gérer plusieurs transporteurs.

### Fiche transporteur

Champs proposés :
- nom ;
- coordonnées ;
- téléphone ;
- informations de contact ;
- notes ;
- statut actif/inactif.

### Grille tarifaire

Chaque transporteur doit pouvoir avoir ses propres tarifs, notamment selon :
- wilaya ;
- mode de livraison (domicile, bureau ou autre) ;
- tarif de livraison ;
- date d’entrée en vigueur, si nécessaire.

L’utilisateur doit pouvoir modifier les tarifs. Une mise à jour de la grille ne doit pas changer les frais enregistrés sur les commandes historiques.

### Suivi

Sur chaque commande :
- transporteur choisi ;
- mode de livraison ;
- frais appliqués ;
- référence de suivi facultative ;
- statut de commande ;
- notes de livraison.

Les frais affichés par défaut doivent être calculés à partir de la grille du transporteur choisi, de la wilaya et du mode de livraison. L’utilisateur peut les ajuster pour une commande particulière, avec conservation de la valeur appliquée.

## 5.7 Fournisseurs et achats

Créer une fiche par fournisseur avec :
- nom ;
- téléphone ;
- coordonnées ;
- adresse ;
- notes ;
- historique des achats ;
- total des achats.

Un achat fournisseur doit contenir :
- fournisseur ;
- date ;
- produits et variantes ;
- quantités ;
- coût unitaire ;
- coût total ;
- frais supplémentaires éventuels ;
- montant payé ;
- montant restant dû, si le paiement est partiel ;
- notes et justificatif facultatif.

La validation d’un achat doit pouvoir créer automatiquement les mouvements d’entrée de stock correspondants. Éviter de saisir deux fois les mêmes entrées.

L’historique des coûts doit être conservé : modifier le prix d’achat d’une variante ne doit pas réécrire les anciens achats.

## 5.8 Finances, dépenses et rentabilité

Créer un module financier permettant de distinguer clairement :
- chiffre d’affaires des commandes ;
- ventes livrées/encaissées ;
- frais de livraison ;
- coûts d’achat des produits ;
- dépenses publicitaires ;
- autres dépenses opérationnelles ;
- remboursements et retours ;
- résultat estimé ;
- bénéfice distribuable.

Chaque dépense doit comporter :
- catégorie ;
- montant en DA ;
- date ;
- description ;
- utilisateur ayant saisi l’opération ;
- justificatif facultatif ;
- référence éventuelle à une campagne, un produit ou une commande.

Prévoir au minimum des catégories administrables, par exemple publicité, transport, emballage, achat de marchandise et autres frais.

Les calculs de bénéfice doivent être documentés et ne pas mélanger les flux de trésorerie, le chiffre d’affaires et le résultat comptable. Les règles précises de comptabilisation des commandes refusées, retours, frais transporteur et coûts de revient doivent être paramétrables ou validées avant mise en production.

## 5.9 Comptes des associés et répartition 50/50

Deux associés initiaux, chacun avec un compte personnel et les mêmes droits applicatifs.

Le module doit suivre séparément, pour chaque associé :
- avances injectées dans l’activité ;
- remboursements reçus ;
- dépenses personnelles payées pour l’entreprise et à rembourser ;
- retraits ou prélèvements ;
- solde du compte associé ;
- historique daté de chaque opération.

Chaque opération doit préciser :
- associé concerné ;
- type d’opération ;
- montant ;
- date ;
- motif ;
- justificatif facultatif ;
- utilisateur qui l’a enregistrée.

**Règle impérative :** les avances et remboursements ne sont pas des bénéfices et ne modifient pas automatiquement le partage 50/50.

Le partage des bénéfices est calculé séparément :
- bénéfice distribuable validé ;
- part de l’associé A : 50 % ;
- part de l’associé B : 50 % ;
- distributions déjà effectuées ;
- solde restant à distribuer.

Ne jamais assimiler automatiquement une avance d’un associé à une augmentation de sa part de bénéfice. Toute distribution doit être enregistrée comme une opération distincte.

## 5.10 Bilans et rapports

Reprendre le bilan hebdomadaire du tableur et l’étendre.

Rapports filtrables par période :
- nombre de commandes ;
- commandes par statut ;
- montant total des commandes ;
- montant des ventes livrées ;
- frais de livraison ;
- dépenses ;
- achats fournisseurs ;
- bénéfice estimé selon la règle validée ;
- performances par produit et variante ;
- performances par wilaya ;
- performances par transporteur ;
- nouveaux clients et clients récurrents ;
- taux d’annulation/retour, si les données permettent un calcul fiable.

Prévoir les périodes : jour, semaine, mois et période personnalisée.

Les rapports doivent afficher la définition de chaque indicateur. Ajouter l’export CSV ou Excel en priorité ; PDF peut être ajouté ensuite.

# 6. Navigation et expérience utilisateur

Navigation mobile recommandée :
1. Accueil
2. Commandes
3. Clients
4. Catalogue / Stock
5. Plus : transporteurs, fournisseurs, finances, associés, rapports et paramètres.

Principes UX :
- interface moderne et professionnelle ;
- priorité à la rapidité de saisie ;
- boutons suffisamment grands ;
- formulaires adaptés au téléphone ;
- recherche visible ;
- filtres faciles à utiliser ;
- retours visuels clairs après chaque action ;
- confirmations pour les opérations sensibles ;
- états vides explicatifs ;
- messages d’erreur compréhensibles ;
- aucune donnée fictive dans l’application livrée.

La création de commande doit rester un formulaire unique, organisé en sections repliables si nécessaire, mais sans changer d’écran.

# 7. Architecture technique recommandée

Cette section est une proposition technique destinée à rendre le projet concret et maintenable.

## 7.1 Application

**Flutter** est recommandé pour produire une application Android et iOS à partir d’une base de code commune.

Exigences :
- code structuré par modules ;
- composants UI réutilisables ;
- gestion centralisée des états ;
- validation des formulaires ;
- gestion propre des erreurs et du chargement ;
- configuration distincte développement et production.

## 7.2 Backend et base de données

**Supabase avec PostgreSQL** est recommandé :
- authentification ;
- base relationnelle PostgreSQL ;
- API sécurisée ;
- règles d’accès ;
- stockage des images et justificatifs ;
- sauvegardes et migrations.

La base doit être relationnelle. Ne pas stocker toutes les commandes dans un champ JSON ou dans une seule table géante.

Les règles métier sensibles doivent être contrôlées côté backend ou via des fonctions transactionnelles, pas uniquement dans l’interface mobile.

## 7.3 Sécurité

- authentification individuelle pour chaque associé ;
- aucun mot de passe partagé ;
- droits identiques pour les deux comptes initiaux ;
- accès aux données réservé aux utilisateurs autorisés ;
- politiques de sécurité au niveau des lignes (RLS) ;
- clés secrètes jamais intégrées dans l’application mobile ;
- journalisation des actions sensibles ;
- validation des données côté serveur ;
- sauvegardes automatiques et procédure de restauration documentée.

L’architecture doit permettre d’ajouter ultérieurement d’autres utilisateurs avec des rôles distincts, sans rendre cette fonction obligatoire dans la première version.

## 7.4 Synchronisation

Les données sont centralisées dans le cloud. Toute modification validée doit être visible sur les autres appareils après synchronisation.

Le mode hors ligne n’est pas requis pour la première version. Afficher clairement une erreur si une action ne peut pas être enregistrée faute de connexion. Ne jamais annoncer qu’une commande est enregistrée si le serveur ne l’a pas confirmée.

# 8. Modèle de données relationnel minimal

Créer au minimum les tables suivantes. Les noms peuvent être adaptés, mais les relations et règles doivent être conservées.

| Table | Rôle |
|---|---|
| `profiles` | Utilisateurs et profils des associés |
| `customers` | Fiches clients |
| `customer_addresses` | Adresses des clients |
| `products` | Catalogue des produits |
| `product_variants` | Variantes et références vendables |
| `orders` | Commandes |
| `order_items` | Lignes de commande |
| `order_status_history` | Historique des statuts |
| `carriers` | Transporteurs |
| `carrier_rates` | Tarifs par wilaya et mode |
| `suppliers` | Fournisseurs |
| `purchases` | Achats fournisseurs |
| `purchase_items` | Détail des achats |
| `stock_movements` | Mouvements de stock |
| `expenses` | Dépenses opérationnelles |
| `partner_transactions` | Avances, remboursements et mouvements des associés |
| `profit_distributions` | Distributions de bénéfices |
| `attachments` | Justificatifs et fichiers, si nécessaire |
| `audit_logs` | Journal des opérations importantes |
| `app_settings` | Paramètres métier |

### Relations principales

- Un client possède plusieurs commandes.
- Une commande possède plusieurs lignes de commande.
- Une ligne de commande référence une variante, tout en conservant une copie historique du nom, de la référence et du prix appliqué.
- Un produit possède plusieurs variantes.
- Une variante possède plusieurs mouvements de stock.
- Un transporteur possède plusieurs tarifs.
- Une commande référence un transporteur et conserve les frais réellement appliqués.
- Un fournisseur possède plusieurs achats.
- Un achat possède plusieurs lignes d’achat.
- Un achat validé génère les mouvements de stock correspondants.
- Un associé possède plusieurs transactions personnelles.
- Une distribution de bénéfice est indépendante des avances et remboursements.

### Champs techniques communs

Pour les tables principales, prévoir selon pertinence :
- identifiant UUID ;
- `created_at` ;
- `updated_at` ;
- `created_by` ;
- `updated_by`.

Utiliser des contraintes de clés étrangères, des index sur les champs de recherche et des transactions pour les opérations qui modifient plusieurs tables.

# 9. Règles de cohérence et intégrité

1. Un numéro de commande est unique.
2. Une variante possède une référence unique.
3. Une commande ne peut pas être enregistrée sans lignes d’articles, sauf décision métier explicite.
4. Les montants sont stockés en type numérique adapté, jamais en texte.
5. Les montants monétaires sont en DA.
6. Une commande conserve un instantané de ses prix et frais au moment de sa validation.
7. Une modification du catalogue ne réécrit jamais l’historique.
8. Les mouvements de stock ne sont jamais supprimés silencieusement.
9. Toute correction de stock est un nouveau mouvement traçable.
10. Un achat validé ne doit pas générer deux fois les mêmes entrées de stock.
11. Un changement de statut est historisé.
12. Les opérations financières sont traçables et ne sont pas confondues avec les ventes.
13. Les avances d’associés ne modifient pas le partage des bénéfices.
14. Les deux comptes initiaux ont les mêmes droits.
15. Les données d’un client ne sont pas dupliquées volontairement ; proposer une détection avant création.
16. Les suppressions d’objets déjà référencés doivent être remplacées par une désactivation ou un archivage.

# 10. Importation des données existantes

Prévoir un outil d’import depuis le fichier Excel/Google Sheets actuel.

Importer :
- catalogue ;
- variantes ;
- prix ;
- stocks ;
- commandes ;
- lignes de commande ;
- clients, dans la mesure où les informations sont disponibles.

L’import doit :
- afficher un aperçu avant validation ;
- détecter les lignes invalides ;
- signaler les doublons possibles ;
- produire un rapport d’import ;
- permettre de corriger les erreurs ;
- ne pas écraser les données déjà présentes sans confirmation ;
- conserver les anciens montants et statuts.

Ne pas supposer que les cellules vides représentent zéro. Ne pas importer les formules comme des valeurs métier : recalculer les montants avec les règles de l’application et comparer les résultats.

# 11. Tests et critères d’acceptation

L’application ne sera considérée comme fonctionnelle que si les scénarios suivants réussissent.

### Commandes
- Créer une commande avec un client et un article.
- Créer une commande avec plusieurs produits et variantes.
- Calculer correctement les lignes, remises, frais de livraison et total.
- Modifier un prix catalogue et vérifier qu’une ancienne commande reste inchangée.
- Modifier le statut et retrouver l’historique.
- Rechercher une commande par téléphone et numéro.

### Clients
- Créer un client.
- Retrouver le même client par téléphone.
- Afficher la vue simplifiée et la fiche complète.
- Afficher ses commandes et ses totaux selon les règles de calcul.

### Stocks
- Ajouter un achat et vérifier l’entrée de stock.
- Enregistrer une correction et retrouver son motif.
- Déclencher une alerte au seuil configuré.
- Annuler une commande et vérifier la règle de libération du stock validée.

### Transporteurs
- Créer deux transporteurs.
- Définir des tarifs différents par wilaya et mode.
- Vérifier que le tarif proposé correspond au transporteur, à la wilaya et au mode choisis.
- Modifier la grille et vérifier que les anciennes commandes conservent leurs frais historiques.

### Fournisseurs
- Créer un fournisseur.
- Enregistrer un achat avec plusieurs variantes.
- Vérifier le coût total, le montant payé et le stock entrant.

### Finances et associés
- Enregistrer une dépense.
- Enregistrer une avance d’un associé.
- Enregistrer son remboursement.
- Vérifier que ces mouvements ne changent pas le partage 50/50.
- Enregistrer une distribution de bénéfice et vérifier la séparation des comptes.

### Synchronisation et sécurité
- Se connecter sur deux appareils.
- Créer une commande sur le premier.
- Vérifier qu’elle apparaît sur le second après synchronisation.
- Vérifier que chaque associé peut effectuer les opérations autorisées.
- Vérifier qu’un utilisateur non authentifié ne peut pas accéder aux données.

### Qualité
- Aucun bouton décoratif/inactif.
- Aucun écran contenant des données fictives en production.
- Aucun calcul financier essentiel uniquement simulé côté interface.
- Aucun crash sur les parcours principaux.
- Messages d’erreur et confirmations compréhensibles.

# 12. Livrables exigés

Le développement doit fournir :
1. Code source complet de l’application Flutter.
2. Application Android installable (APK de test et procédure de génération AAB).
3. Projet iOS compilable et procédure de génération/signature.
4. Backend Supabase configuré.
5. Schéma SQL complet.
6. Migrations versionnées.
7. Politiques de sécurité RLS.
8. Fonctions backend et règles métier.
9. Procédure de création des deux comptes associés.
10. Guide d’installation et de configuration.
11. Guide utilisateur en français.
12. Procédure d’import des données du tableur.
13. Tests automatisés des calculs et workflows critiques.
14. Documentation de sauvegarde et restauration.
15. Liste des limites connues et des décisions restant à valider.

Le code doit être maintenable, commenté lorsque nécessaire, et organisé de façon à permettre à une autre IA ou à un développeur de reprendre le projet.

# 13. Décisions métier à valider avant la mise en production

Ne pas inventer les réponses. Prévoir une configuration ou demander confirmation :

1. À quel statut une quantité est-elle réservée puis réellement déduite du stock ?
2. Le stock négatif est-il interdit ou autorisé avec avertissement ?
3. Une commande « Livrée » est-elle automatiquement considérée comme encaissée, ou faut-il un statut de paiement séparé ?
4. Comment traiter les frais transporteur en cas de refus, retour ou livraison échouée ?
5. Quelle formule exacte définit le bénéfice distribuable ?
6. Le coût de revient utilisé pour le bénéfice est-il le coût enregistré au moment de la vente ou une méthode de valorisation du stock ?
7. Les remises sont-elles appliquées à une ligne, à toute la commande, ou aux deux ?
8. Faut-il suivre les paiements partiels des clients ?
9. Faut-il gérer plusieurs adresses par client dès la première version ?
10. Faut-il joindre des photos, factures et justificatifs dès la première version ?

# 14. Instructions impératives à l’IA de développement

Tu es un ingénieur logiciel senior chargé de concevoir et développer l’application DINAMO SPORT à partir de ce cahier des charges.

Respecte les consignes suivantes :

- Ne livre pas uniquement une maquette : construis les fonctionnalités réelles, le backend et la base de données.
- Ne remplace pas PostgreSQL par un tableur, un stockage local ou un grand document JSON.
- N’invente pas les règles métier indiquées comme « À valider ».
- Commence par analyser le cahier des charges et produire un plan d’implémentation, le schéma de données et les migrations.
- Signale les contradictions ou informations manquantes avant de prendre une décision irréversible.
- Développe par modules cohérents et testables.
- Après chaque module, exécute les tests et corrige les erreurs avant de poursuivre.
- Utilise des transactions pour les opérations qui modifient simultanément commandes, stocks, achats ou finances.
- Vérifie les permissions côté backend, pas seulement dans l’interface.
- Conserve les instantanés historiques des prix, frais et informations utiles.
- N’ajoute pas de données fictives dans la base de production.
- Ne présente jamais une fonctionnalité comme terminée si elle n’est pas connectée à la base de données et testée.
- Documente les commandes d’installation, de lancement, de migration et de déploiement.
- Si une fonctionnalité ne peut pas être terminée, indique précisément ce qui manque et ne simule pas son fonctionnement.

**Ordre de réalisation recommandé :**
1. Architecture, base de données, authentification et sécurité.
2. Catalogue, variantes et stocks.
3. Clients et commandes sur un seul écran.
4. Transporteurs et tarifs.
5. Fournisseurs et achats.
6. Dépenses, comptes associés et distributions 50/50.
7. Tableau de bord et rapports.
8. Import des données existantes.
9. Tests complets, optimisation et déploiement Android/iOS.

**Résultat attendu :** une application DINAMO SPORT réellement opérationnelle, sécurisée, synchronisée, documentée et évolutive, utilisable quotidiennement par les deux associés sur Android et iPhone.
