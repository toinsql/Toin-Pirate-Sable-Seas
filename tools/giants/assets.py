"""Everything around the giants that is data: loot, item models, tags, recipes and both languages.
Run from the repository root: python3 tools/giants/assets.py"""
import json, os

RES = 'src/main/resources'
A = f'{RES}/assets/sableseas'
D = f'{RES}/data/sableseas'
# Own namespace for words and sounds: the game merges every namespace, so the mod's big files stay untouched.
OWN = f'{RES}/assets/sableseas_giants'


def put(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write('\n')


# name: (pt, en, loot) loot: extra meat drops, bone drops, prize drops as (item, min, max[, chance])
S = 'sableseas:'
BEASTS = {
    'boiuna': ('Boiúna', 'Boiúna', dict(meat=[('minecraft:slime_ball', 0, 1)], prize=[(S + 'boiuna_lantern', 1, 1), ('minecraft:emerald', 3, 8)], secret=[(S + 'norato_ring', 1, 1)])),
    'tamarutaca': ('Tamarutaca-Trovão', 'Thunder Mantis', dict(meat=[('minecraft:prismarine_shard', 0, 2)], prize=[(S + 'thunder_club', 1, 1), ('minecraft:prismarine_crystals', 6, 14)])),
    'krakhul': ('Krakhul', 'Krakhul', dict(meat=[('minecraft:ink_sac', 0, 2)], arm=[(S + 'kraken_arm', 1, 2)], prize=[(S + 'kraken_grapple', 1, 1), ('minecraft:heart_of_the_sea', 0, 1)], secret=[('minecraft:music_disc_relic', 1, 1), ('minecraft:diamond', 4, 9), (S + 'kraken_arm', 2, 4)])),
    'bernardo': ('Bernardo, o Eremita', 'Bernard the Hermit', dict(meat=[('minecraft:kelp', 0, 1)], prize=[(S + 'hermit_conch', 1, 1)], galleon=[('minecraft:gunpowder', 6, 14), ('minecraft:iron_ingot', 6, 12), ('minecraft:gold_ingot', 3, 8), ('minecraft:spruce_planks', 16, 32)], secret=[('minecraft:gold_block', 1, 2), ('minecraft:diamond', 2, 5), ('minecraft:emerald', 6, 12), ('minecraft:spyglass', 1, 1), ('minecraft:music_disc_creator_music_box', 1, 1, .5)])),
    'breu': ('Breu, o Monge do Mar', 'Pitch, the Sea Monk', dict(meat=[('minecraft:ink_sac', 1, 2)], prize=[('minecraft:echo_shard', 3, 6), (S + 'umibozu_ladle', 1, 1)], secret=[(S + 'umibozu_ladle', 1, 1), ('minecraft:echo_shard', 1, 3)])),
    'raijura': ('Raijura', 'Raijura', dict(meat=[('minecraft:glowstone_dust', 0, 2)], prize=[(S + 'storm_harpoon', 1, 1)], secret=[('minecraft:lightning_rod', 1, 1), ('minecraft:nether_star', 1, 1, .1), ('minecraft:diamond', 1, 3)])),
    'candeeiro': ('Candeeiro do Abismo', 'Lamp of the Abyss', dict(meat=[('minecraft:glow_ink_sac', 0, 2)], lamp=[(S + 'abyss_lure', 1, 1)], prize=[('minecraft:sea_lantern', 4, 9), ('minecraft:prismarine_crystals', 6, 14)], secret=[('minecraft:diamond', 3, 7), ('minecraft:heart_of_the_sea', 1, 1), ('minecraft:enchanted_golden_apple', 1, 1, .25), (S + 'giant_bone', 3, 6)])),
    'sorvedouro': ('Sorvedouro', 'The Drain', dict(bone=[('minecraft:prismarine', 1, 3)], prize=[(S + 'maelstrom_heart', 1, 1)], secret=[('minecraft:gold_ingot', 4, 12), ('minecraft:emerald', 3, 8), ('minecraft:iron_block', 1, 2), ('minecraft:nautilus_shell', 1, 3), ('minecraft:trident', 1, 1, .2), ('minecraft:diamond', 1, 3)])),
    'cipactra': ('Cipactra', 'Cipactra', dict(meat=[('minecraft:leather', 0, 2)], tooth=[('minecraft:emerald', 1, 3), (S + 'giant_bone', 1, 2)], prize=[(S + 'maw_blade', 1, 1)], secret=[('minecraft:golden_boots', 1, 1), ('minecraft:ancient_debris', 1, 2), ('minecraft:diamond', 1, 3)])),
    'carranca': ('Carranca-Rei', 'The Figurehead King', dict(meat=[('minecraft:red_dye', 0, 1)], mask=[(S + 'carranca_mask', 1, 1)], prize=[('minecraft:netherite_scrap', 2, 4), ('minecraft:diamond', 4, 9)], secret=[('minecraft:totem_of_undying', 1, 1), ('minecraft:emerald', 8, 16)])),
    'comelua': ('Come-Lua', 'Moon-Eater', dict(meat=[(S + 'moon_scale', 0, 2)], prize=[(S + 'moon_shard', 1, 1), ('minecraft:netherite_ingot', 1, 2), ('minecraft:diamond', 6, 12)], secret=[('minecraft:enchanted_golden_apple', 1, 1), (S + 'moon_scale', 4, 9)])),
    'tartaruga': ('Tartaruga-Ilha', 'Island Turtle', dict(meat=[('minecraft:moss_block', 0, 2)], bone=[('minecraft:turtle_scute', 0, 2)], prize=[('minecraft:turtle_scute', 6, 12), ('minecraft:emerald', 4, 9)], secret=[('minecraft:heart_of_the_sea', 1, 1), ('minecraft:ancient_debris', 1, 2), ('minecraft:golden_apple', 1, 3)])),
    'arraia': ('Arraia-Véu', 'Veil Ray', dict(meat=[('minecraft:phantom_membrane', 0, 1)], prize=[(S + 'veil_cape', 1, 1)])),
    'tubarao': ('Tubarão-Constelação', 'Constellation Shark', dict(meat=[('minecraft:glow_ink_sac', 0, 1)], prize=[(S + 'star_chart', 1, 1), ('minecraft:amethyst_shard', 5, 12)])),
    'peixelua': ('Peixe-Lua-Jangada', 'Raft Sunfish', dict(meat=[('minecraft:slime_ball', 0, 1)], prize=[('minecraft:prismarine_crystals', 8, 16)], parasite=[('minecraft:prismarine_shard', 0, 2), ('minecraft:slime_ball', 0, 1), ('minecraft:string', 0, 1), ('minecraft:nautilus_shell', 1, 1, .08)], secret=[(S + 'moon_scale', 2, 4), ('minecraft:emerald', 3, 6)])),
    'baiacu': ('Baiacu-Balão', 'Balloon Puffer', dict(meat=[('minecraft:pufferfish', 0, 1)], prize=[(S + 'puffer_bladder', 1, 1), ('minecraft:cactus', 4, 9)])),
    'medusa': ('Medusa-Lanterna', 'Lantern Jelly', dict(meat=[('minecraft:glowstone_dust', 1, 3), ('minecraft:slime_ball', 0, 2)], prize=[('minecraft:sea_lantern', 3, 6), ('minecraft:glow_berries', 4, 9)], secret=[('minecraft:sea_lantern', 1, 2), ('minecraft:amethyst_shard', 2, 5)])),
    'nautilo': ('Náutilo-Torre', 'Tower Nautilus', dict(meat=[('minecraft:ink_sac', 0, 1)], bone=[('minecraft:nautilus_shell', 0, 1)], prize=[('minecraft:nautilus_shell', 4, 8), (S + 'moon_scale', 2, 4)])),
    'cavalo': ('Cavalo-Marinho-Rei', 'Seahorse King', dict(meat=[('minecraft:kelp', 0, 2)], prize=[('minecraft:saddle', 1, 1), ('minecraft:gold_ingot', 6, 14), ('minecraft:tube_coral', 2, 5)], secret=[('minecraft:golden_carrot', 2, 5)])),
    'barriga': ('Barriga da baleia', 'Whale belly', dict(crate=[(S + 'ambergris', 1, 1, .35), ('minecraft:gold_ingot', 1, 5, .6), ('minecraft:emerald', 1, 4, .5), ('minecraft:cooked_cod', 1, 4, .7), ('minecraft:gunpowder', 1, 3, .8), ('minecraft:experience_bottle', 1, 4, .4), ('minecraft:diamond', 1, 2, .25), ('minecraft:torch', 1, 4, .5)], prize=[(S + 'ambergris', 1, 3), ('minecraft:cod', 2, 6)], secret=[(S + 'ambergris', 2, 4), ('minecraft:totem_of_undying', 1, 1, .25), ('minecraft:diamond', 2, 5)])),
    'fantasma': ('Navio Fantasma', 'Ghost Ship', dict(prize=[('minecraft:echo_shard', 2, 5), ('minecraft:gold_ingot', 6, 16), ('minecraft:diamond', 2, 6), ('minecraft:experience_bottle', 6, 14), (S + 'moon_scale', 1, 3)], chest=[('minecraft:gold_ingot', 8, 20), ('minecraft:emerald', 5, 14), ('minecraft:golden_apple', 1, 2, .6), ('minecraft:music_disc_13', 1, 1, .4), ('minecraft:name_tag', 1, 1, .4), ('minecraft:enchanted_golden_apple', 1, 1, .08)], secret=[('minecraft:totem_of_undying', 1, 1), ('minecraft:heart_of_the_sea', 1, 1, .5), ('minecraft:soul_lantern', 1, 3), ('minecraft:diamond', 3, 8)])),
    'sombra': ('A Sombra', 'The Shadow', {}),
    'jangada': ('Jangada', 'Raft', dict(crate=[('minecraft:bread', 1, 4, .6), ('minecraft:gold_nugget', 4, 16, .7), ('minecraft:emerald', 1, 3, .4), ('minecraft:string', 2, 6, .6), ('minecraft:map', 1, 1, .4), ('minecraft:oak_planks', 3, 9), ('minecraft:iron_ingot', 1, 5, .5)])),
    'baleia': ('Baleia-Catedral', 'Cathedral Whale', dict(meat=[(S + 'blubber', 0, 2)], prize=[(S + 'ambergris', 1, 3)])),
}

ITEMS = {
    'giant_meat': ('Carne de gigante', 'Giant meat'),
    'giant_steak': ('Bife de gigante', 'Giant steak'),
    'giant_bone': ('Osso de gigante', 'Giant bone'),
    'carving_knife': ('Facão de carnear', 'Carving knife'),
    'kraken_arm': ('Tentáculo de kraken', 'Kraken tentacle'),
    'moon_scale': ('Escama de lua', 'Moon scale'),
    'blubber': ('Banha de baleia', 'Blubber'),
}
# Name and what it does.
TROPHIES = {
    'boiuna_lantern': ('Lanterna da Boiúna', 'Boiúna Lantern', 'Acenda pra hipnotizar quem estiver na sua frente', 'Light it to mesmerise whatever stands before you'),
    'norato_ring': ('Anel de Norato', 'Ring of Norato', 'Com ele no bolso, a água é sua casa', 'While you carry it, water is home'),
    'kraken_grapple': ('Gancho de Kraken', 'Kraken Grapple', 'Agarra blocos, navios e gigantes e puxa você até lá', 'Grabs blocks, ships and giants and pulls you there'),
    'thunder_club': ('Clava do Trovão', 'Thunder Club', 'Botão direito: soco de cavitação. Molhado dói o dobro', 'Right click: a cavitation punch, twice as hard when wet'),
    'hermit_conch': ('Concha do Eremita', 'Hermit\'s Conch', 'Ergue uma casca em volta de você que devolve projéteis', 'Raises a shell around you that sends projectiles back'),
    'umibozu_ladle': ('Concha sem Fundo', 'Bottomless Ladle', 'Esvazia o porão alagado do navio em que você está', 'Bails out the flooded ship you stand on'),
    'storm_harpoon': ('Arpão da Tempestade', 'Storm Harpoon', 'Chama três raios onde você olha', 'Calls three bolts where you look'),
    'abyss_lure': ('Isca do Abismo', 'Abyss Lure', 'Na mão, clareia a noite. Use em alto-mar pra chamar um monstro', 'In hand, it lights the night. Use it out at sea to call a monster'),
    'maelstrom_heart': ('Coração do Sorvedouro', 'Maelstrom Heart', 'Abre um redemoinho que arrasta e machuca', 'Opens a whirlpool that drags and hurts'),
    'maw_blade': ('Lâmina Boca-de-Cipactra', 'Cipactra Maw Blade', 'Cada golpe devolve um pouco de vida', 'Every blow gives back some life'),
    'moon_shard': ('Lasca da Lua', 'Moon Shard', 'Você e quem está perto pulam como na lua. De noite, cura', 'You and those nearby leap as on the moon. At night it heals'),
    'carranca_mask': ('Máscara do Carranca-Rei', 'Carranca King Mask', 'No bolso, espanta males. Use pra fazer os inimigos fugirem', 'Carried, it wards off ills. Use it to make enemies flee'),
    'veil_cape': ('Véu da Arraia', 'Ray Veil', 'Salta alto e plana pra onde você olha', 'Leap high and glide where you look'),
    'star_chart': ('Carta Estelar', 'Star Chart', 'Desenha uma constelação que aponta o naufrágio mais perto', 'Draws a constellation that points to the nearest wreck'),
    'puffer_bladder': ('Bexiga de Baiacu', 'Puffer Bladder', 'Infla e leva você pra cima. Debaixo d\'água, direto pra superfície', 'Inflates and carries you up. Underwater, straight to the surface'),
    'giant_bait': ('Isca de gigante', 'Giant bait', 'Jogue em alto-mar pra chamar um animal gigante', 'Throw it out at sea to call a giant animal'),
    'ambergris': ('Âmbar-gris', 'Ambergris', 'Queime como incenso: cura e dá sorte a quem estiver perto', 'Burn it as incense: heals and brings luck to those nearby'),
}

WORDS = {
    'commands.sableseas.event.start': ('Começou: %s', 'Started: %s'),
    'commands.sableseas.event.stop': ('%s eventos encerrados', '%s events stopped'),
    'commands.sableseas.event.no_place': ('Aqui não cabe esse evento. Ele precisa de mar fundo por perto, e o santelmo precisa de um navio', "There is no room for that event here. It needs deep sea nearby, and St. Elmo's fire needs a ship"),
    'commands.sableseas.event.info': ('%s: há %s s, a %s blocos', '%s: %s s old, %s blocks away'),
    'commands.sableseas.event.cost': ('%s eventos no mar, custam %s µs por tick', '%s events at sea, costing %s µs per tick'),
    'event.sableseas.navio_fantasma': ('Navio fantasma', 'Ghost ship'),
    'event.sableseas.granizo': ('Chuva de granizo', 'Hailstorm'),
    'event.sableseas.onda_gigante': ('Onda gigante', 'Rogue wave'),
    'event.sableseas.tromba_dagua': ("Tromba d'água", 'Waterspout'),
    'event.sableseas.fogo_de_santelmo': ('Fogo de santelmo', "St. Elmo's fire"),
    'event.sableseas.mar_de_leite': ('Mar de leite', 'Milky sea'),
    'event.sableseas.sereias': ('Nevoeiro das sereias', 'Siren fog'),
    'event.sableseas.sombra': ('A Sombra', 'The Shadow'),
    'event.sableseas.naufrago': ('Náufrago', 'Castaway'),
    'event.sableseas.cardume_dourado': ('Cardume dourado', 'Golden shoal'),
    'event.sableseas.erupcao': ('Erupção submarina', 'Underwater eruption'),
    'event.sableseas.lanternas': ('Lanternas dos afogados', 'Lanterns of the drowned'),
    'entity.sableseas.castaway': ('Náufrago', 'Castaway'),
    'death.attack.sableseas.sea_event': ('%1$s foi levado pelo mar', '%1$s was taken by the sea'),
    'death.attack.sableseas.sea_event.player': ('%1$s foi levado pelo mar enquanto lutava com %2$s', '%1$s was taken by the sea while fighting %2$s'),
    'message.sableseas.fantasma.near': ('Um sino toca onde não tem nenhum navio.', 'A bell rings where there is no ship.'),
    'message.sableseas.fantasma.through': ('Ele passou por dentro de você.', 'It went right through you.'),
    'message.sableseas.fantasma.lamp': ('Uma lanterna se apagou. Faltam %s.', 'One lamp went out. %s to go.'),
    'message.sableseas.fantasma.gone': ('Sem luz, ele não acha mais este mundo.', 'With no light, it can no longer find this world.'),
    'message.sableseas.fantasma.peace': ('A tripulação tira o chapéu. Alguém, enfim, acendeu uma luz por eles.', 'The crew take off their hats. At last somebody lit a light for them.'),
    'message.sableseas.granizo.start': ('O vento gelou de repente. Entre no navio ou ponha um capacete.', 'The wind turns icy. Get below deck or put on a helmet.'),
    'message.sableseas.granizo.end': ('O granizo passou.', 'The hail is over.'),
    'message.sableseas.onda.start': ('O mar está recuando. Vem uma onda enorme do %s: aponte a proa pra ela!', 'The sea is pulling back. A huge wave is coming from the %s: point your bow at it!'),
    'message.sableseas.onda.good': ('De proa! O navio subiu a onda inteira.', 'Bow first! The ship climbed the whole wave.'),
    'message.sableseas.onda.bad': ('Pegou de lado! O porão está enchendo.', 'It hit the side! The hold is filling.'),
    'message.sableseas.wind.n': ('norte', 'north'),
    'message.sableseas.wind.ne': ('nordeste', 'northeast'),
    'message.sableseas.wind.e': ('leste', 'east'),
    'message.sableseas.wind.se': ('sudeste', 'southeast'),
    'message.sableseas.wind.s': ('sul', 'south'),
    'message.sableseas.wind.sw': ('sudoeste', 'southwest'),
    'message.sableseas.wind.w': ('oeste', 'west'),
    'message.sableseas.wind.nw': ('noroeste', 'northwest'),
    'message.sableseas.tromba.start': ("Uma tromba d'água! Dizem que um tiro de canhão desmancha ela.", 'A waterspout! They say a cannon shot breaks it.'),
    'message.sableseas.tromba.hit': ('Ela balançou! Mais!', 'It wavers! Again!'),
    'message.sableseas.tromba.gone': ('A coluna desabou. Está chovendo tudo que ela tinha levado.', 'The column collapses. Everything it had taken is raining down.'),
    'message.sableseas.santelmo.start': ('Fogo azul na ponta dos mastros. É bom sinal: o navio está protegido.', 'Blue fire on the mastheads. A good sign: the ship is protected.'),
    'message.sableseas.santelmo.bottle': ('Você engarrafou o fogo de santelmo.', "You bottled St. Elmo's fire."),
    'message.sableseas.leite.start': ('O mar inteiro está acendendo por baixo.', 'The whole sea is lighting up from below.'),
    'message.sableseas.sereias.start': ('Tem alguém cantando no nevoeiro. Tape os ouvidos com cera, se amarre no mastro ou toque mais alto.', 'Someone is singing in the fog. Stop your ears with wax, tie yourself to the mast, or play louder.'),
    'message.sableseas.sereias.wax': ('Cera de abelha nos ouvidos. Silêncio.', 'Beeswax in your ears. Silence.'),
    'message.sableseas.sereias.tied': ('Amarrado no mastro. Canção: %s%%', 'Tied to the mast. Song: %s%%'),
    'message.sableseas.sereias.heard': ('Você ouviu a canção inteira e está vivo. Pouca gente pode dizer isso.', 'You heard the whole song and lived. Few can say that.'),
    'message.sableseas.sereias.music': ('Sua música contra a delas: %s%%', 'Your music against theirs: %s%%'),
    'message.sableseas.sereias.beaten': ('Elas perderam o tom. O nevoeiro abre.', 'They lost the tune. The fog lifts.'),
    'message.sableseas.sombra.start': ('O mar ficou mudo. Tem alguma coisa passando embaixo do navio. Não faça barulho.', 'The sea has gone quiet. Something is passing under the ship. Make no noise.'),
    'message.sableseas.sombra.noise': ('Ela está ouvindo... %s%%', 'It is listening... %s%%'),
    'message.sableseas.sombra.spared': ('A Sombra foi embora sem saber que você existe.', 'The Shadow is gone and never knew you were there.'),
    'message.sableseas.naufrago.start': ('Alguém está acenando de uma jangada. Leve comida.', 'Somebody is waving from a raft. Bring food.'),
    'message.sableseas.naufrago.trap': ('Era uma isca. Os pés dele estavam pingando.', 'It was bait. His feet were dripping.'),
    'message.sableseas.naufrago.saved': ('Ele chora de alegria e te dá o que salvou do naufrágio.', 'He weeps for joy and gives you what he saved from the wreck.'),
    'message.sableseas.cardume.start': ('Um cardume dourado! Jogue a linha ou pule nele.', 'A golden shoal! Cast a line or jump in.'),
    'message.sableseas.erupcao.start': ('A água está fervendo. Saia de perto!', 'The water is boiling. Get away!'),
    'message.sableseas.erupcao.island': ('Nasceu uma ilha que não está em mapa nenhum.', 'An island was born that is on no map.'),
    'message.sableseas.erupcao.end': ('O fundo do mar se acalmou.', 'The sea floor has settled.'),
    'message.sableseas.lanternas.start': ('Lanternas de papel descem com a corrente. Elas estão indo pra algum lugar.', 'Paper lanterns drift by on the current. They are going somewhere.'),
    'message.sableseas.lanternas.given': ('Sua luz foi junto com as outras. Alguém lá embaixo agradece.', 'Your light joined the others. Somebody down there is grateful.'),
    'message.sableseas.lanternas.end': ('É aqui que elas param. Eles deixaram uma coisa pra você.', 'This is where they stop. They left something for you.'),
    'bossbar.sableseas.tickle': ('Cócegas na baleia', 'Tickling the whale'),
    'message.sableseas.belly.hint': ('A baleia te engoliu inteiro. Tem umas luzinhas saindo da parede... e ela parece sentir cócegas.', 'The whale swallowed you whole. Little lights grow out of the walls... and she seems to be ticklish.'),
    'message.sableseas.belly.tide': ('O estômago roncou. Sai do chão!', 'The stomach rumbles. Get off the floor!'),
    'message.sableseas.belly.laugh': ('Cócegas: %s%%', 'Tickles: %s%%'),
    'message.sableseas.belly.sneeze': ('Aaah... aaaaAAAH...', 'Aaah... aaaaAAAH...'),
    'book.sableseas.guest': ('Diário do último hóspede', 'Diary of the last guest'),
    'book.sableseas.guest.1': ('Dia 1\n\nEngolido. Navio, tripulação, jantar, tudo.\n\nÉ mais bonito do que eu esperava. Parece uma igreja.', 'Day 1\n\nSwallowed. Ship, crew, dinner, all of it.\n\nIt is prettier than I expected. It looks like a church.'),
    'book.sableseas.guest.2': ('Dia 4\n\nEncostei sem querer numa das luzes da parede e o chão inteiro tremeu.\n\nAcho que ela RIU.', 'Day 4\n\nI brushed against one of the lights on the wall and the whole floor shook.\n\nI think she LAUGHED.'),
    'book.sableseas.guest.3': ('Dia 9\n\nQuando o estômago ronca, o suco sobe. As dobras da parede e o convés do meu barco ficam secos.\n\nFumaça também faz cócegas nela.', 'Day 9\n\nWhen the stomach rumbles, the juice rises. The folds of the wall and the deck of my boat stay dry.\n\nSmoke tickles her too.'),
    'book.sableseas.guest.4': ('Dia 12\n\nLembrei da minha avó: pimenta no nariz e a gente espirra.\n\nPimenta eu não tenho. Mas tenho pólvora, e aquela campainha pendurada na garganta...\n\nAmanhã eu tento.', 'Day 12\n\nI remembered my grandmother: pepper up the nose and out comes the sneeze.\n\nI have no pepper. I do have gunpowder, and that thing hanging in the throat...\n\nTomorrow I will try.'),
    'commands.sableseas.giant.spawned': ('%s a %s blocos', '%s, %s blocks away'),
    'commands.sableseas.giant.unknown': ('Não existe gigante chamado %s', 'No giant is called %s'),
    'commands.sableseas.giant.no_water': ('Falta mar fundo por aqui', 'The sea is too shallow around here'),
    'commands.sableseas.giant.none': ('Nenhum gigante carregado', 'No giant is loaded'),
    'commands.sableseas.giant.act': ('%s agora faz o ato %s', '%s now does act %s'),
    'commands.sableseas.giant.fell': ('%s tombou', '%s was felled'),
    'commands.sableseas.giant.remove': ('%s sumiu', '%s is gone'),
    'commands.sableseas.giant.info': ('%s: vida %s de %s, ato %s, fase %s, a %s blocos, em %s', '%s: health %s of %s, act %s, phase %s, %s blocks away, at %s'),
    'commands.sableseas.giant.cost': ('%s corpos no mar, colisão e cascos custam %s µs por tick', '%s bodies at sea, footing and hulls cost %s µs per tick'),
    'message.sableseas.lure.shallow': ('Só funciona em alto-mar, com água funda.', 'It only works out at sea, in deep water.'),
    'message.sableseas.lure.monster': ('Alguma coisa viu a luz e está vindo.', 'Something saw the light and is coming.'),
    'message.sableseas.lure.animal': ('Alguma coisa grande sentiu o cheiro.', 'Something big caught the scent.'),
    'message.sableseas.chart': ('As estrelas apontam um naufrágio a %s blocos.', 'The stars point to a wreck %s blocks away.'),
    'message.sableseas.tartaruga.friend': ('A tartaruga gostou de você. Olhe pra onde quer ir.', 'The turtle likes you. Look where you want to go.'),
    'message.sableseas.arraia.horn': ('Ela ouviu. Segure firme!', 'It heard you. Hold on!'),
    'message.sableseas.tubarao.nothing': ('As estrelas dela não apontam pra nada por aqui.', 'Its stars point nowhere around here.'),
    'message.sableseas.tubarao.wreck': ('As estrelas apontam um naufrágio a %s blocos. Fique em cima que ele te leva.', 'The stars point to a wreck %s blocks away. Stay on its back and it will take you there.'),
    'message.sableseas.tubarao.here': ('É aqui embaixo.', 'It is down here.'),
    'message.sableseas.peixelua.clean': ('Limpinho! Segura que ele vai pular de alegria.', 'All clean! Hold on, it is about to jump for joy.'),
    'message.sableseas.cavalo.bow': ('O rei devolveu a reverência. Toque nele pra montar.', 'The king bows back. Touch it to ride.'),
    'message.sableseas.breu.ask': ('A mão enorme se abre: "...empresta um balde?"', 'The huge hand opens: "...lend me a bucket?"'),
    'message.sableseas.breu.bucket': ('Ele agradece. E começa a encher o seu navio.', 'It thanks you. And starts filling your ship.'),
    'message.sableseas.breu.scoop': ('Ele tenta encher o balde sem fundo. De novo. E de novo.', 'It tries to fill the bucket with no bottom. Again. And again.'),
    'message.sableseas.breu.bow': ('O monge abaixa a cabeça. Você ganhou dele.', 'The monk lowers its head. You have beaten it.'),
    'message.sableseas.candeeiro.sleep': ('A luz apaga, e o bicho dorme de boca aberta.', 'The light goes out, and the beast sleeps with its mouth open.'),
    'message.sableseas.carranca.bow': ('O rei vê a sua cara de abóbora e faz uma reverência.', 'The king sees your pumpkin face and bows.'),
    'message.sableseas.comelua.dark': ('A lua sumiu do céu. Dizem que ele não aguenta sino, panela nem berrante.', 'The moon is gone from the sky. They say it cannot stand bells, pots or horns.'),
    'message.sableseas.comelua.noise': ('Barulho: %s%%', 'Racket: %s%%'),
    'message.sableseas.comelua.out': ('Ele cuspiu a lua! Agora!', 'It spat out the moon! Now!'),
    'message.sableseas.comelua.keep': ('A lua fica com você mais um pouco.', 'The moon stays with you a little longer.'),
    'message.sableseas.comelua.back': ('A lua volta pro céu.', 'The moon goes back to the sky.'),
    'message.sableseas.bernardo.bare': ('O galeão desabou! Bernardo está pelado e com vergonha.', 'The galleon is gone! Bernard is bare and embarrassed.'),
    'message.sableseas.bernardo.cabin': ('A cabine do capitão ainda estava trancada.', 'The captain\'s cabin was still locked.'),
    'message.sableseas.boiuna.free': ('O leite quebra o encanto. A pele de cobra fica no mar, e o que morava nela vai embora livre.', 'The milk breaks the spell. The snake\'s skin stays in the sea, and what lived in it leaves free.'),
}


# What the old merchant pays with, one thing per coin.
TRADES = {
    'nautilo_trade': [('minecraft:prismarine_crystals', 2, 6, 10), ('minecraft:experience_bottle', 2, 5, 8), ('minecraft:name_tag', 1, 1, 5), ('minecraft:diamond', 1, 2, 5), ('minecraft:tnt', 2, 5, 6), ('minecraft:sponge', 1, 2, 5), ('minecraft:music_disc_wait', 1, 1, 2), ('minecraft:ender_pearl', 1, 3, 6), (S + 'giant_bone', 2, 4, 6), (S + 'moon_scale', 1, 2, 4), ('minecraft:trident', 1, 1, 1)],
    'nautilo_nacre': [('minecraft:heart_of_the_sea', 1, 1, 3), ('minecraft:diamond', 2, 4, 6), ('minecraft:totem_of_undying', 1, 1, 1), ('minecraft:trident', 1, 1, 3), ('minecraft:echo_shard', 1, 3, 4), (S + 'moon_scale', 2, 5, 5), ('minecraft:golden_apple', 1, 2, 5)],
}


# What the events leave behind.
EVENTS = {
    'granizo': [('minecraft:blue_ice', 1, 3), ('minecraft:salmon', 1, 2, .5), ('minecraft:diamond', 1, 1, .25), ('minecraft:goat_horn', 1, 1, .12), ('minecraft:prismarine_crystals', 1, 4, .4)],
    'onda': [('minecraft:cod', 1, 4), ('minecraft:kelp', 2, 6), ('minecraft:nautilus_shell', 1, 1, .4), ('minecraft:sea_pickle', 1, 3, .5), ('minecraft:gold_ingot', 1, 4, .35), ('minecraft:trident', 1, 1, .04)],
    'tromba': [('minecraft:tropical_fish', 0, 2), ('minecraft:cod', 0, 3), ('minecraft:oak_planks', 0, 3), ('minecraft:lily_pad', 0, 2, .4), ('minecraft:nautilus_shell', 1, 1, .15), ('minecraft:gold_nugget', 0, 8, .4), ('minecraft:breeze_rod', 1, 2, .25)],
    'santelmo': [('minecraft:experience_bottle', 2, 4)],
    'sereias': [('minecraft:nautilus_shell', 1, 3), ('minecraft:heart_of_the_sea', 1, 1, .12), ('minecraft:prismarine_crystals', 4, 10), ('minecraft:music_disc_otherside', 1, 1, .12), ('minecraft:brain_coral', 1, 3), ('minecraft:amethyst_shard', 2, 7)],
    'sombra': [('minecraft:echo_shard', 1, 2), ('minecraft:prismarine_crystals', 2, 6), ('minecraft:heart_of_the_sea', 1, 1, .15), (S + 'giant_bone', 1, 3, .5), ('minecraft:sculk_catalyst', 1, 1, .25)],
    'naufrago': [('minecraft:emerald', 5, 12), ('minecraft:compass', 1, 1, .5), ('minecraft:golden_apple', 1, 1, .4), ('minecraft:diamond', 1, 3, .5), (S + 'giant_bait', 1, 1, .6)],
    'cardume': [('minecraft:tropical_fish', 1, 1), ('minecraft:gold_nugget', 2, 7, .6)],
    'cardume_linha': [('minecraft:gold_ingot', 1, 3), ('minecraft:emerald', 1, 2, .3), ('minecraft:nautilus_shell', 1, 1, .12), ('minecraft:golden_carrot', 1, 2, .3)],
    'cardume_toque': [('minecraft:gold_nugget', 3, 9), ('minecraft:gold_ingot', 1, 1, .35), ('minecraft:tropical_fish', 1, 1, .5)],
    'erupcao': [('minecraft:ancient_debris', 1, 2, .5), ('minecraft:diamond', 2, 5), ('minecraft:obsidian', 3, 8), ('minecraft:magma_cream', 2, 5), ('minecraft:fire_charge', 3, 8)],
    'erupcao_pedra': [('minecraft:magma_cream', 0, 2), ('minecraft:raw_iron', 1, 4, .5), ('minecraft:raw_gold', 1, 3, .35), ('minecraft:quartz', 1, 4, .4), ('minecraft:diamond', 1, 1, .08)],
    'lanternas': [('minecraft:golden_apple', 1, 2), ('minecraft:diamond', 2, 5), ('minecraft:lantern', 2, 5), ('minecraft:writable_book', 1, 1), ('minecraft:emerald', 4, 10), ('minecraft:name_tag', 1, 1, .5)],
    'lanternas_oferta': [('minecraft:totem_of_undying', 1, 1, .5), ('minecraft:heart_of_the_sea', 1, 1, .5), ('minecraft:diamond', 3, 7)],
}


# The logbook. name: (title pt, en, text pt, en, icon, parent, frame). Hunts are given by the game, the rest by Feats.java.
HUNTS = {
    'boiuna': ('minecraft:lantern', 'Aquela luz não era um navio', 'That light was no ship', 'Derrote a Boiúna', 'Defeat the Boiúna'), 'tamarutaca': (S + 'thunder_club', 'Luva de pelica', 'Kid gloves', 'Derrote a Tamarutaca-Trovão', 'Defeat the Thunder Mantis'),
    'krakhul': (S + 'kraken_arm', 'Abraço apertado', 'A tight hug', 'Derrote o Krakhul', 'Defeat Krakhul'), 'bernardo': (S + 'hermit_conch', 'Ordem de despejo', 'Eviction notice', 'Derrote Bernardo, o Eremita', 'Defeat Bernard the Hermit'),
    'breu': (S + 'umibozu_ladle', 'Luz no breu', 'A light in the pitch', 'Derrote o Monge do Mar', 'Defeat the Sea Monk'), 'raijura': (S + 'storm_harpoon', 'Para-raios', 'Lightning rod', 'Derrote a Raijura', 'Defeat Raijura'),
    'candeeiro': (S + 'abyss_lure', 'Apaga a luz', 'Lights out', 'Derrote o Candeeiro do Abismo', 'Defeat the Lamp of the Abyss'), 'sorvedouro': (S + 'maelstrom_heart', 'Indigestão', 'Indigestion', 'Derrote o Sorvedouro', 'Defeat the Drain'),
    'cipactra': (S + 'maw_blade', 'Sete bocas a menos', 'Seven mouths fewer', 'Derrote a Cipactra', 'Defeat Cipactra'), 'carranca': (S + 'carranca_mask', 'Cai a máscara', 'The mask comes off', 'Derrote o Carranca-Rei', 'Defeat the Figurehead King'),
    'comelua': (S + 'moon_shard', 'Devolve a lua', 'Give back the moon', 'Derrote o Come-Lua', 'Defeat the Moon-Eater'),
}
FEATS = {
    'jonas': ('Jonas', 'Jonah', 'Entre na baleia e saia de lá', 'Go into the whale and come back out', S + 'ambergris', 'raiz', 'goal'),
    'amigo_tartaruga': ('Ilha à venda', 'Island for sale', 'Conquiste a Tartaruga-Ilha', 'Win over the Island Turtle', 'minecraft:kelp', 'raiz', 'task'),
    'amigo_cavalo': ('Vossa majestade', 'Your majesty', 'Receba a reverência do Cavalo-Marinho-Rei', 'Be bowed to by the Seahorse King', 'minecraft:golden_carrot', 'raiz', 'task'),
    'amigo_tubarao': ('Segue a estrela', 'Follow the star', 'Chegue a um naufrágio nas costas do Tubarão-Constelação', 'Reach a wreck on the back of the Constellation Shark', S + 'star_chart', 'raiz', 'task'),
    'onda': ('De proa', 'Bow first', 'Suba uma onda gigante de frente', 'Climb a rogue wave head on', 'minecraft:heart_of_the_sea', 'raiz', 'goal'),
    'tromba': ('Tiro no vento', 'A shot in the wind', 'Desmanche uma tromba d\'água', 'Break a waterspout', 'minecraft:wind_charge', 'raiz', 'goal'),
    'sereias': ('Amarrado no mastro', 'Tied to the mast', 'Ouça a canção inteira das sereias e sobreviva', 'Hear the whole song of the sirens and live', 'minecraft:honeycomb', 'raiz', 'challenge'),
    'sombra': ('Nem um pio', 'Not a peep', 'Deixe a Sombra passar sem ela saber de você', 'Let the Shadow pass without it knowing about you', 'minecraft:sculk', 'raiz', 'goal'),
    'naufrago': ('Um prato de comida', 'A plate of food', 'Salve um náufrago', 'Save a castaway', 'minecraft:bread', 'raiz', 'task'),
    'lanternas': ('Pra onde elas vão', 'Where they go', 'Siga as lanternas dos afogados até o fim', 'Follow the lanterns of the drowned to the end', 'minecraft:lantern', 'raiz', 'task'),
    'fantasma': ('Descansem em paz', 'Rest in peace', 'Livre o mar do navio fantasma', 'Rid the sea of the ghost ship', 'minecraft:soul_lantern', 'raiz', 'goal'),
}
# Hidden until found.
SECRETS = {
    'boiuna': ('A cobra Norato', 'Norato the snake', 'Quebre o encanto da Boiúna', 'Break the Boiúna\'s spell'), 'krakhul': ('Pé de valsa', 'Eight left feet', 'Faça o Krakhul dançar até o fim da música', 'Make Krakhul dance the whole song'),
    'bernardo': ('Serviço de quarto', 'Room service', 'Abra a cabine do capitão', 'Open the captain\'s cabin'), 'breu': ('Balde furado', 'A bucket with a hole', 'Vença o monge na esperteza', 'Outwit the monk'),
    'raijura': ('Curto-circuito', 'Short circuit', 'Descarregue a Raijura', 'Discharge Raijura'), 'candeeiro': ('Boa noite', 'Good night', 'Ponha o Candeeiro pra dormir', 'Put the Lamp of the Abyss to sleep'),
    'sorvedouro': ('Comida estragada', 'Bad food', 'Dê ao Sorvedouro algo que não desce', 'Feed the Drain something that won\'t go down'), 'cipactra': ('Perdeu a bota', 'Lost a boot', 'Dê à Cipactra o que ela sempre pega', 'Give Cipactra what she always takes'),
    'carranca': ('Entre reis', 'Between kings', 'Seja reconhecido pelo Carranca-Rei', 'Be recognised by the Figurehead King'), 'comelua': ('Lua cheia', 'Full moon', 'Fique com a lua', 'Keep the moon'),
    'tamarutaca': ('Olho no olho', 'Eye to eye', 'Encare a Tamarutaca com algo que ela nunca viu', 'Stare the Thunder Mantis down with something she has never seen'), 'tartaruga': ('Oferenda', 'Offering', 'Deixe um presente na ruína da Tartaruga-Ilha', 'Leave a gift in the ruin on the Island Turtle'),
    'peixelua': ('Banho e tosa', 'Spa day', 'Deixe o Peixe-Lua-Jangada brilhando', 'Leave the Raft Sunfish shining'), 'medusa': ('Sino do fundo', 'The bell below', 'Toque pra Medusa-Lanterna', 'Ring for the Lantern Jelly'),
    'barriga': ('Pimenta no nariz', 'Pepper up the nose', 'Ache a saída mais curta da baleia', 'Find the short way out of the whale'), 'fantasma': ('Uma luz por eles', 'A light for them', 'Dê paz à tripulação do navio fantasma', 'Give the crew of the ghost ship peace'),
}


def logbook(pt, en):
    def page(name, icon, title, text, criteria, parent='raiz', frame='task', hidden=False, root=False):
        i = f'advancement.sableseas.{name}'
        pt[i], en[i], pt[i + '.text'], en[i + '.text'] = title[0], title[1], text[0], text[1]
        d = {'icon': {'id': icon}, 'title': {'translate': i}, 'description': {'translate': i + '.text'}, 'frame': frame, 'hidden': hidden, 'announce_to_chat': not root, 'show_toast': not root}
        if root:
            d['background'] = 'minecraft:textures/block/dark_prismarine.png'
        o = {'display': d, 'criteria': criteria}
        if not root:
            o['parent'] = f'sableseas_giants:{parent}'
        put(f'{RES}/data/sableseas_giants/advancement/{name}.json', o)
    done = {'done': {'trigger': 'minecraft:impossible'}}
    page('raiz', S + 'giant_bone', ('Diário de bordo', 'Logbook'), ('O que existe lá fora, e o que você fez a respeito', 'What is out there, and what you did about it'), {'at_sea': {'trigger': 'minecraft:location', 'conditions': {'player': [{'condition': 'minecraft:location_check', 'predicate': {'biomes': '#minecraft:is_ocean'}}]}}}, root=True)
    for n, (icon, p, e, tp, te) in HUNTS.items():
        page(f'caca_{n}', icon, (p, e), (tp, te), {'felled': {'trigger': 'minecraft:player_killed_entity', 'conditions': {'entity': [{'condition': 'minecraft:entity_properties', 'entity': 'this', 'predicate': {'type': S + n}}]}}}, frame='challenge' if n in ('comelua', 'carranca', 'krakhul') else 'goal')
    for n, (p, e, tp, te, icon, parent, frame) in FEATS.items():
        page(n, icon, (p, e), (tp, te), done, parent, frame)
    for n, (p, e, tp, te) in SECRETS.items():
        parent = f'caca_{n}' if n in HUNTS else {'barriga': 'jonas', 'tartaruga': 'amigo_tartaruga', 'fantasma': 'fantasma'}.get(n, 'raiz')
        page(f'segredo_{n}', 'minecraft:spyglass', (p, e), (tp, te), done, parent, 'challenge', hidden=True)


def drops(rows):
    pools = []
    for r in rows:
        e = {'type': 'minecraft:item', 'name': r[0], 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': r[1], 'max': r[2]}}]}
        p = {'rolls': 1, 'entries': [e]}
        if len(r) > 3:
            p['conditions'] = [{'condition': 'minecraft:random_chance', 'chance': r[3]}]
        pools.append(p)
    return {'type': 'minecraft:chest', 'pools': pools}


HANDHELD = {'thunder_club', 'maw_blade', 'storm_harpoon', 'umibozu_ladle', 'kraken_grapple', 'abyss_lure'}


CAPTIONS = {
    'clang': ('Golpe ricocheteia', 'Blow glances off'), 'chip': ('Casca racha', 'Shell chips'), 'squish': ('Carne cede', 'Flesh gives'), 'tear': ('Carne se rasga', 'Flesh tears'),
    'splash': ('Algo enorme cai na água', 'Something huge hits the water'), 'crash': ('O mar explode', 'The sea explodes'), 'roar': ('Gigante ruge', 'Giant roars'), 'growl': ('Gigante rosna', 'Giant growls'),
    'screech': ('Gigante guincha', 'Giant screeches'), 'hiss': ('Gigante sibila', 'Giant hisses'), 'song': ('Gigante canta', 'Giant sings'), 'sneeze': ('Baleia espirra', 'Whale sneezes'),
    'gulp': ('Algo é engolido', 'Something is swallowed'), 'crack': ('Madeira estala', 'Timber cracks'), 'boom': ('Estrondo', 'Boom'), 'charge': ('Energia se acumula', 'Power builds up'),
    'zap': ('Descarga elétrica', 'Electric discharge'), 'hum': ('Zumbido', 'Humming'), 'whisper': ('Sussurros', 'Whispers'), 'bell': ('Sino ao longe', 'Distant bell'), 'breath': ('Respiração funda', 'Deep breath'),
    'step': ('Passo pesado', 'Heavy step'), 'heart': ('Coração bate', 'Heart beats'), 'hail': ('Granizo cai', 'Hail falls'), 'wind': ('Vento uiva', 'Wind howls'), 'drone': ('Zunido profundo', 'Deep drone'), 'chime': ('Sinos de cristal', 'Crystal chimes'), 'siren': ('Alguém canta no nevoeiro', 'Someone sings in the fog'),
}


def recipes():
    def cook(kind, item, out, ticks):
        put(f'{D}/recipe/{out}_{kind}.json', {'type': f'minecraft:{kind}', 'category': 'food', 'ingredient': {'item': S + item}, 'result': {'id': S + out}, 'experience': .5, 'cookingtime': ticks})
    cook('smelting', 'giant_meat', 'giant_steak', 200)
    cook('smoking', 'giant_meat', 'giant_steak', 100)
    cook('campfire_cooking', 'giant_meat', 'giant_steak', 500)

    def craft(out, n, pattern, key):
        put(f'{D}/recipe/{out}.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': pattern, 'key': {k: {'item': v} for k, v in key.items()}, 'result': {'id': S + out, 'count': n}})
    craft('carving_knife', 1, ['  I', ' I ', 'S  '], {'I': 'minecraft:iron_ingot', 'S': 'minecraft:stick'})
    craft('giant_bait', 1, ['MGM', 'GSG', 'MGM'], {'M': 'minecraft:cod', 'G': 'minecraft:glow_berries', 'S': 'minecraft:string'})
    put(f'{D}/recipe/giant_bait_meat.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': [{'item': S + 'giant_meat'}, {'item': S + 'giant_meat'}, {'item': S + 'moon_scale'}], 'result': {'id': S + 'giant_bait', 'count': 2}})
    put(f'{D}/recipe/bone_meal_from_giant_bone.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': [{'item': S + 'giant_bone'}], 'result': {'id': 'minecraft:bone_meal', 'count': 9}})
    put(f'{RES}/data/neoforge/data_maps/item/furnace_fuels.json', {'values': {S + 'blubber': {'burn_time': 3200}}})


def main():
    pt, en = {}, {}
    for name, (p, e, loot) in BEASTS.items():
        pt[f'entity.sableseas.{name}'], en[f'entity.sableseas.{name}'] = p, e
        put(f'{D}/loot_table/giants/{name}_meat.json', drops([(S + 'giant_meat', 1, 3)] + loot.get('meat', [])))
        put(f'{D}/loot_table/giants/{name}_bone.json', drops([(S + 'giant_bone', 1, 2), ('minecraft:bone', 1, 3)] + loot.get('bone', [])))
        for k in loot:
            if k not in ('meat', 'bone'):
                put(f'{D}/loot_table/giants/{name}_{k}.json', drops(loot[k]))
    for name, rows in TRADES.items():
        put(f'{D}/loot_table/giants/{name}.json', {'type': 'minecraft:chest', 'pools': [{'rolls': 1, 'entries': [
            {'type': 'minecraft:item', 'name': r[0], 'weight': r[3], 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': r[1], 'max': r[2]}}]} for r in rows]}]})
    for k, rows in EVENTS.items():
        put(f'{D}/loot_table/giants/event_{k}.json', drops(rows))
    put(f'{D}/damage_type/sea_event.json', {'message_id': 'sableseas.sea_event', 'scaling': 'when_caused_by_living_non_player', 'exhaustion': .1})
    # Other mods: add your mobs to this tag, or drop a file next to this one in your own namespace.
    put(f'{D}/tags/entity_type/ghost_ship_crew.json', {'values': []})
    put(f'{D}/sableseas_ghost_crew/default.json', {'replace': False, 'mobs': [
        {'entity': 'minecraft:skeleton', 'weight': 10}, {'entity': 'minecraft:stray', 'weight': 6}, {'entity': 'minecraft:drowned', 'weight': 10}, {'entity': 'minecraft:bogged', 'weight': 4},
        {'entity': 'minecraft:wither_skeleton', 'weight': 2, 'nbt': '{HandItems:[{id:"minecraft:iron_sword",count:1},{}],HandDropChances:[0f,0f]}'}]})
    for k, (p, e) in ITEMS.items():
        pt[f'item.sableseas.{k}'], en[f'item.sableseas.{k}'] = p, e
        put(f'{A}/models/item/{k}.json', {'parent': 'minecraft:item/' + ('handheld' if k in ('carving_knife',) else 'generated'), 'textures': {'layer0': f'sableseas:item/{k}'}})
    for k, (p, e, tp, te) in TROPHIES.items():
        i = f'item.sableseas.{k}'
        pt[i], en[i], pt[i + '.tip'], en[i + '.tip'] = p, e, tp, te
        put(f'{A}/models/item/{k}.json', {'parent': 'minecraft:item/' + ('handheld' if k in HANDHELD else 'generated'), 'textures': {'layer0': f'sableseas:item/{k}'}})
    recipes()
    for k, (p, e) in CAPTIONS.items():
        pt[f'subtitles.sableseas.giant_{k}'], en[f'subtitles.sableseas.giant_{k}'] = p, e
    logbook(pt, en)
    for k, (p, e) in WORDS.items():
        pt[k], en[k] = p, e
    put(f'{OWN}/lang/pt_br.json', pt)
    put(f'{OWN}/lang/en_us.json', en)
    put(f'{D}/tags/item/carving_knives.json', {'values': [S + 'carving_knife']})


main()
