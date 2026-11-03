# Sticker assets

Originals (2048px JPG) stay in this folder. The app uses 512px WebP copies in
`app/src/main/res/drawable-nodpi/`. The `avatarKey` stored in the database is the part after
`sticker_`, so **never rename a shipped file**. Add new ones instead.

Stickers have an opaque **white background** (no transparency), so always show them on a white
rounded surface (see `StickerAvatar`) so they look right in dark theme too.

Display names were confirmed by the user (2026-11-03). Fix a display name freely, but keep the key.

| avatarKey        | Display name         | Original file prefix          |
|------------------|----------------------|-------------------------------|
| lycanroc         | Lycanroc             | 861854180_4358221417655651    |
| reuniclus        | Reuniclus            | 862037017_4358220877655705    |
| eternatus        | Eternatus            | 862037024_4358222317655561    |
| rayquaza_shiny   | Shiny Rayquaza       | 863381655_4358222324322227    |
| eevee            | Eevee                | 863511389_4358221544322305    |
| chewtle          | Chewtle              | 863535331_4358221804322279    |
| duskull          | Duskull              | 867706188_4358221727655620    |
| mimikyu          | Mimikyu              | 867881032_4358221020989024    |
| deoxys           | Deoxys               | 868005820_4358221717655621    |
| smeargle         | Smeargle             | 868351161_4358222540988872    |
| flareon          | Flareon              | 868541950_4358221104322349    |
| toxapex          | Toxapex              | 868901772_4358222477655545    |
| whirlipede       | Whirlipede           | 869130307_4358220787655714    |
| shuppet          | Shuppet              | 869829873_4358220924322367    |
| cubone           | Cubone               | 870303703_4358220807655712    |
| furret           | Furret               | 870303703_4358222527655540    |
| chesnaught       | Chesnaught           | 870394319_4358220947655698    |
| zangoose_shiny   | Shiny Zangoose       | 870931129_4358220994322360    |
| purrloin         | Purrloin             | 871180049_4358221764322283    |
| shellder         | Shellder             | 871718076_4358220867655706    |
| kangaskhan       | Kangaskhan           | 871794922_4358220780989048    |
| snorlax          | Snorlax              | 873068454_4358221277655665    |
| snorlax_shiny    | Shiny Snorlax        | 873202301_4358221300988996    |
| greavard         | Greavard             | 874539707_4358221597655633    |
| goomy            | Goomy                | 874666723_4358222464322213    |
| raichu           | Raichu               | 875029924_4358222077655585    |
| capsakid         | Capsakid             | 875556649_4358220817655711    |
| totodile         | Totodile             | 879843021_4358221237655669    |
| sprigatito       | Sprigatito           | 879962443_4358221577655635    |

Other:
- `mascot_dragonite.webp` is from `dragonite.jpeg`, with its fake checkerboard background removed (real
  transparency). It's the **trainer's avatar** (also used for empty states and the splash screen) and
  isn't offered in the trainee avatar picker. It carries a tiny artist credit near the
  feet: leave it in.
