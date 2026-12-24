"""Keeps the Ponder texts in step: English comes from NavigationPonder.java, Portuguese from the table below.

Run from the root of the repository: python3 tools/manobras/assets/lessons.py
It stops when a lesson has more or fewer lines in one language than in the other.
"""
import json, re, sys

JAVA = 'src/main/java/com/toin/piratesableseas/navigation/NavigationPonder.java'
LANG = 'src/main/resources/assets/sableseas/lang/'
PT = {
    'loft_design': ['Cortar uma vela',
        'Clique na bancada e escolha a vela: as redondas vão numa verga, as outras vão ao longo do navio, num mastro ou num estai.',
        'Arraste um canto com o botão direito para mudar o tamanho. No corte livre, o botão esquerdo molda a borda.',
        'Pinte cada face com o pincel ou solte uma foto na janela. Depois salve o molde.',
        'Clique de novo na bancada com lã na mão para cortar a vela. A tela mostra quantas são precisas.',
        'A tesoura tira a vela do lugar, com o corte e a pintura.'],
    'navigation': ['Aparelhar uma vela redonda',
        'Monte a verga atravessada no mastro, com a largura da vela. Deixe livre a altura da vela embaixo dela.',
        'Clique na verga com a vela, pelo lado da proa. A primeira vela do navio diz para que lado é a frente.',
        'Leve linha e use a ferramenta de aparelhamento: primeiro no guincho, depois nos moitões do caminho e por último na verga.',
        'Clique no guincho para assumir. Segure W para recolher o pano e S para abrir. Shift solta.',
        'Espaço põe o pano por davante: o vento empurra do lado errado, o navio para e depois dá ré. Espaço de novo enche a vela.'],
    'fore_and_aft': ['Velas de lado e a ré',
        'Ponha um aro no mastro, na altura do alto da vela. Carangueja, bermuda, latina, junco e as outras de lado vão todas nele.',
        'Clique no aro com a vela, pelo lado da popa. A retranca acha o vento sozinha.',
        'Clique no mastro para assumir. W recolhe e S abre a vela, A e D mexem na escota.',
        'Bujarrona e vela de estai vão num estai ou no gurupés, com um mastro alinhado atrás.',
        'Espaço põe o pano por davante. O navio para e dá ré. S no timão de convés ou num cunho dá a mesma ordem.'],
    'studding': ['Cutelos',
        'Corte um cutelo na bancada e clique numa verga que já tenha vela redonda. Um só já dá o par.',
        'Eles abrem sozinhos com o vento por trás e a vela toda aberta. Não precisam de cabo.',
        'Quando o vento vem de lado ou a vela é recolhida, eles fecham também.'],
    'spar_support': ['O mastro e o que ele carrega',
        'Comece com uma base de mastro no convés.',
        'Clique no mastro com outro na mão e ele sobe um bloco. Mastro mais alto leva vela mais alta.',
        'A verga segura uma vela redonda. Ela atravessa o mastro ou fica um bloco à frente dele.',
        'O aro de mastro segura uma vela de lado.',
        'O estai segura uma bujarrona ou vela de estai, até 20 blocos à frente de um mastro. A retranca segura uma vela redonda mesmo sem mastro.',
        'Com a ferramenta de aparelhamento, ligue cunhos dos dois bordos a um mastro reforçado. Cada um ajuda as velas a aguentar temporal sem rasgar.',
        'A escada de corda é o caminho para subir.'],
    'sheets': ['Guincho, cunho e cabos',
        'Com linha no inventário, use a ferramenta de aparelhamento num guincho, em até seis moitões e depois na verga ou no pano.',
        'O guincho abre e recolhe a vela. Um eixo do Create atrás dele, ou redstone, também faz isso.',
        'O cunho é ligado do mesmo jeito, e gira a vela. Clique nele para assumir.',
        'A e D giram todas as vergas daquele mastro. A marca verde na tela mostra onde o vento enche melhor.',
        'S põe o pano por davante para parar e dar ré. W enche de novo.',
        'Linha no cunho troca o cabo da verga para o canto da vela, e volta. A tesoura corta o cabo.'],
    'rudder': ['Leme no rolamento mecânico',
        'Na popa, leve o eixo do timão até um rolamento mecânico virado para baixo.',
        'No rolamento, escolha “Apenas colocar perto do angulo inicial”, para a pá continuar virada.',
        'Cole as pás do leme entre si embaixo do rolamento, na linha do navio. Só governa a pá que está dentro da água.',
        'Clique no timão de convés e gire com A e D. Uma volta e meia dá 45 graus de leme.',
        'Cada volta completa faz um clique. O sino avisa que o leme está no meio.',
        'Do timão de convés, S manda todas as velas darem ré e W enche de novo.'],
    'course': ['Manter o rumo',
        'A bitácula leva a bússola. A ponta vermelha é o norte.',
        'A até cinco blocos de um timão de convés, ela também segura o rumo.',
        'Clique nela e largue o timão: ela governa sozinha, e a marca dourada mostra o rumo. Vento e onda não desviam mais o navio.',
        'Quem pega no timão volta a mandar. Ao soltar, a direção nova vira o rumo.',
        'Clique na bitácula mais uma vez para soltar o timão.'],
    'seamanship': ['Vento e deriva',
        'As quilhas vão alinhadas com a proa, embaixo do casco. Dentro da água, elas não deixam o vento empurrar o navio de lado.',
        'No alto do mastro, o bico da galinha do vento aponta para onde o vento vai.',
        'Clique nela para ver a força do vento. No temporal, recolha pano antes que rasgue.',
        'O timão antigo não gira o leme. Use a ferramenta de aparelhamento nele para ler as avarias, a carga dos cabos e a água do porão.'],
    'sweeps': ['Remar sem vento',
        'Ponha os remos longos na borda, virados para fora, até quatro blocos acima da água.',
        'Clique num deles para remar. W vai avante e S dá ré. Todos os remos do navio acompanham.',
        'A e D giram o navio parado, para sair do porto sem vento.'],
    'bow_parts': ['A proa, peça por peça',
        'Talha-mar: a quina que abre a água. Até quatro, um em cima do outro, tiram quase um terço do arrasto, e o navio corre mais.',
        'Beque: a plataforma de grade à frente do convés. Dá para andar nela, e dali se comandam todas as velas de proa de uma vez.',
        'Gurupés: o mastro deitado que avança sobre a água. Leva a bujarrona mais à frente, onde ela puxa e vira melhor o navio.',
        'Figura de proa: a figura esculpida embaixo do gurupés. São quatro, e cada uma ajuda a tripulação de um jeito.',
        'Escovém: o furo com anel por onde o cabo da âncora sai do casco. O mar fica do lado de fora.',
        'Esporão: um bico de ferro na linha da água. Bata com ele em outro navio e ele abre o casco do inimigo, sem quebrar o seu.'],
    'headsails': ['Bujarrona no gurupés',
        'Clique na ponta do gurupés com uma bujarrona ou vela de estai. Precisa de um mastro alinhado atrás, a até 20 blocos.',
        'Do beque, um clique assume todas as velas à frente dos mastros. Não precisa andar em cima do gurupés.',
        'W recolhe e S abre, A e D mexem nas escotas, e Espaço põe todas por davante para ajudar a virar ou dar ré.'],
    'figureheads': ['Quatro figuras de proa',
        'Pendure uma na proa. Só uma figura vale por navio.',
        'A ferramenta de aparelhamento troca a figura.',
        'Carranca: a cara feia afasta três de cada cinco monstros do mar.',
        'Sereia: sorte para quem pesca a bordo, e o canto das sereias não faz nada com a tripulação.',
        'Leão: em combate, a tripulação sofre menos dano.',
        'Serpente: quem cai no mar perto do navio respira debaixo da água.'],
    'bilge': ['Água no porão',
        'Ponha a bomba de porão no convés, com o bico para fora da borda. Ela puxa do porão inteiro.',
        'Clique nela e segure W ou S. Na mão, joga fora dois blocos e meio de água por segundo, bem mais que um balde.',
        'Um eixo do Create por baixo ou por trás bombeia sem ninguém, até quatro vezes mais rápido.',
        'O embornal vai na amurada, na altura do convés. Chuva e respingo escorrem por ele, e a tampa não deixa o mar entrar.',
        'O sino de bordo toca sozinho quando entra água no porão ou um monstro do mar chega perto, e dá sinal de redstone.'],
    'deck_watch': ['Vigia, sino e lanternas',
        'O cesto da gávea vai no alto do mastro. Suba e entre nele.',
        'Clique nele para vigiar: navios, monstros e jogadores em volta aparecem no horizonte, com nome e distância.',
        'W abre a luneta e S fecha. As setas dizem se a coisa está chegando ou indo embora.',
        'Toque o sino de bordo para avisar todo mundo a bordo. Durante o alarme, um clique deixa ele quieto por um minuto.',
        'A lanterna de bordo acende sozinha ao anoitecer e na trovoada. Clique para apagar.',
        'A ferramenta de aparelhamento troca o vidro: âmbar, vermelho de bombordo, verde de boreste e branco de popa.'],
    'mooring': ['Amarrar no cais',
        'Um cabeço em terra e outro no navio. Também serve de navio para navio.',
        'Clique num e depois no outro com uma guia, a até 24 blocos. O cabo segura o navio quando venta.',
        'Clique no cabeço e segure W para puxar o navio, ou S para dar cabo.',
        'Agache e clique para soltar. A guia volta.',
        'Pendure defensas no costado. A até dois blocos de uma, a batida faz um terço do estrago no casco.'],
    'davits': ['O bote do navio',
        'Ponha o turco na borda, virado para a água.',
        'Clique nele com um bote, com ou sem baú. Ele viaja pendurado do lado de fora.',
        'Clique com a mão vazia e você desce para a água dentro do bote, até 18 blocos.',
        'Encoste de volta e clique no turco de novo: o bote sobe e você fica no convés.'],
    'anchoring': ['Âncora e cabo',
        'Ponha o cabrestante no convés e deixe espaço para andar em volta. O cabo desce pelo furo embaixo dele.',
        'As guias levam o cabo. O cotovelo muda a direção, e o escovém sai pelo lado do casco. As aberturas precisam se encontrar.',
        'Junte o cabrestante e a âncora com o cabo de aço, clicando num e depois no outro. O caminho todo pode ter 48 blocos.',
        'Escolha a âncora pelo tamanho do navio: pequena até 600 blocos, média até 2.500, grande até 6.000. Num navio grande demais, ela arrasta.',
        'Clique no cabrestante com a mão vazia para soltar a âncora. Clique de novo e segure W para içar andando. Shift larga a barra.'],
    'hull_design': ['Um casco que boia bem',
        'Feche o fundo primeiro. O canto de bojo arredonda a quina: o navio arrasta menos água e boia um pouco mais fundo.',
        'Suba os costados sem falhas. O forro naval é fino e leve. O mar entra pelo ponto mais baixo da borda.',
        'A antepara divide o porão, e um rombo alaga só um lado.',
        'Carga e canhão pesam. Deixe o peso embaixo e no meio, senão o navio aderna.',
        'Com o navio montado, use o medidor de calado no casco. Deixe pelo menos um bloco entre a água e a borda, já com a carga.'],
    'lava_drive': ['Navegar na lava',
        'Tudo que encosta na lava precisa ser de obsidiana: placas ocas, cantos de bojo e passa-eixo.',
        'O passa-eixo deixa um eixo deitado atravessar a popa sem entrar uma gota.',
        'A hélice vai do lado de fora, no passa-eixo. Gire o eixo por dentro para ir à frente, e ao contrário para dar ré.',
        'Rombo por onde entra lava pede remendo térmico. Tábua de remendo queima.'],
    'damage_control': ['Rombos e reparos',
        'Feche primeiro o rombo do casco, com tábuas de remendo, por dentro ou por fora.',
        'Depois tire a água: o balde de madeira recolhe, e a bomba de porão faz isso bem mais rápido. Esvazie o balde fora do navio.',
        'O remendo de vela conserta velas, guinchos e as outras peças do aparelho, um nível de avaria cada.',
        'Cinco minutos depois do último tiro, o kit de reparo numa verga repõe as tábuas, toras e ferro que os canhões levaram, 15 por vez. Leve os mesmos blocos com você.',
        'O prazo para reconstruir acaba cinco minutos depois. Cada extensor de reparo dá mais cinco minutos.'],
}
TAG = {'sableseas.ponder.tag.ships': ('Navios', 'Ships'),
       'sableseas.ponder.tag.ships.description': ('Tudo que serve para construir e comandar um navio à vela', 'Everything a sailing ship is built and handled with')}


def english():
    src = open(JAVA, encoding='utf-8').read()
    found = {}
    for body in re.split(r'\n    private static void ', src)[1:]:
        head = re.search(r's\.(?:open|rigged)\("(\w+)","((?:[^"\\]|\\.)*)"', body)
        if head:
            found[head[1]] = [head[2]] + re.findall(r's\.(?:say|speak)\("((?:[^"\\]|\\.)*)"', body)
    return found


if __name__ == '__main__':
    en = english()
    bad = [k for k in set(en) | set(PT) if len(en.get(k, [])) != len(PT.get(k, []))]
    if bad:
        sys.exit('Falta texto em: ' + ', '.join(f'{k} {len(en.get(k, []))}/{len(PT.get(k, []))}' for k in bad))
    for file, table, pick in (('pt_br', PT, 0), ('en_us', en, 1)):
        lang = json.load(open(LANG + file + '.json', encoding='utf-8'))
        lang = {k: v for k, v in lang.items() if not k.startswith('sableseas.ponder.')}
        for lesson in en:
            lines = table[lesson]
            lang[f'sableseas.ponder.{lesson}.header'] = lines[0]
            for i, t in enumerate(lines[1:], 1):
                lang[f'sableseas.ponder.{lesson}.text_{i}'] = t
        lang.update({k: v[pick] for k, v in TAG.items()})
        json.dump(lang, open(LANG + file + '.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
        open(LANG + file + '.json', 'a').write('\n')
    print(len(en), 'aulas,', sum(len(v) - 1 for v in en.values()), 'falas; a mais longa em português tem', max(len(t) for v in PT.values() for t in v), 'letras')
