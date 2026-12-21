# Galerie des presets (serveur local)

Un faux backend Ekoo pour regarder tous les rendus du widget dans les démos, sans envoyer de statistiques en production.

```bash
python3 -I mobile/gallery/server.py        # http://localhost:8789 (PORT=… pour un autre port)
```

Il sert un produit de démonstration (`demo-product.json`) : l'avis de démo d'Ekoo, celui de sa page d'accueil, avec la voix, la transcription et la photo de Johann, son cofondateur. On y trouve :

- **v5** (`/ws/v5/websites/<id>/products/<produit>`) : `p-<preset>` dans la page, `s-<preset>` en bulle flottante, avec les presets du backoffice (`starters.json`) et des variantes vertes `da-vert*` (dans `server.py`).
- **v4** (`/ws/websites/<id>/products/<produit>`) : la config v4 du produit, modifiée par `+v4-<variante>` (`reel`, `grand`, `ouvert`, `blanc`, `inverse`, `photo`, `sansphoto`, `court`).
- Options ajoutées au produit avec `+` : `nophoto`, `thomas` (l'autre photo), `hook`, `open`, `mw-280`…

`thomas.jpg` est un visage généré par IA (this-person-does-not-exist.com) : ce n'est pas une vraie personne. Pas d'étoiles : la note est une fonctionnalité appelée à disparaître.

## Démo Android

Téléphone branché en USB (débogage USB autorisé) :

```bash
adb reverse tcp:8789 tcp:8789
adb shell am start -S -n co.ekoo.demo/co.ekoo.demo.MainActivity --ez EKOO_GALLERY true
```

En haut, `v5` / `v4` change de version et les puces affichent une bulle flottante. Options de lancement : `--es EKOO_GALLERY_VERSION v4`, `--es EKOO_PRESETS "avatar+da-vert,glass"`, `--es EKOO_GALLERY_AUTOPLAY avatar+da-vert`, `--es EKOO_GALLERY_STICKY glass`.

## Démo iOS (simulateur)

```bash
SIMCTL_CHILD_EKOO_GALLERY=1 xcrun simctl launch --terminate-running-process booted co.ekoo.demoios
```

Mêmes options (`SIMCTL_CHILD_EKOO_PRESETS`, `SIMCTL_CHILD_EKOO_GALLERY_AUTOPLAY`, `SIMCTL_CHILD_EKOO_GALLERY_STICKY`). La galerie iOS n'a pas encore le choix v4.
