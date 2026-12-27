# Configuration de la base existante

Le fichier `application-local.properties` contient les paramètres de connexion propres à la machine. Il n'est pas versionné.

## Création

Depuis la racine du projet :

```cmd
copy config\application-local.properties.example config\application-local.properties
notepad config\application-local.properties
```

Modifier au minimum :

```properties
spring.datasource.url=jdbc:mysql://ADRESSE:PORT/NOM_BASE
spring.datasource.username=UTILISATEUR
spring.datasource.password=MOT_DE_PASSE
```

Exemple pour une base MySQL locale :

```properties
spring.datasource.url=jdbc:mysql://127.0.0.1:3306/factures_devis?useUnicode=true&characterEncoding=utf8&serverTimezone=Africa/Douala
spring.datasource.username=app_factures
spring.datasource.password=ChangeMe_2026!
```

Exemple pour une base existante sur un autre poste :

```properties
spring.datasource.url=jdbc:mysql://192.168.1.50:3306/factures_devis?useUnicode=true&characterEncoding=utf8&serverTimezone=Africa/Douala
spring.datasource.username=app_factures
spring.datasource.password=mot_de_passe
```

Le serveur MySQL distant doit autoriser les connexions réseau et l'utilisateur doit avoir le droit de se connecter depuis l'adresse du poste.
