package com.esqueceu.app

import java.text.Normalizer

/** Um ícone offline do catálogo; o PNG correspondente fica em `resources/icons/<id>.png`. */
data class IconEntry(val id: String, val name: String, val keywords: List<String>) {
    val synonyms: List<String> get() = keywords
}

typealias IconOption = IconEntry

/** Catálogo local de ícones Twemoji com nomes em PT-BR, sinônimos e busca sem acentos. */
object IconCatalog {
    const val FALLBACK_ID = "pacote"
    private val ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]{0,39}$")
    private val STOPWORDS = setOf("a", "o", "as", "os", "um", "uma", "de", "da", "do", "das", "dos", "e", "em", "para", "com", "por", "no", "na", "nos", "nas", "ao")

    val entries: List<IconEntry> = listOf(
        IconEntry("banana", "Banana", listOf("banana", "bananas", "banana prata", "prata", "fruta", "frutas", "bananeira")),
        IconEntry("maca", "Maçã", listOf("maçã", "maca", "maçãs", "fruta", "frutas", "apple", "vermelha")),
        IconEntry("laranja", "Laranja", listOf("laranja", "laranjas", "tangerina", "mexerica", "fruta", "frutas", "cítrica")),
        IconEntry("uva", "Uva", listOf("uva", "uvas", "fruta", "frutas", "videira")),
        IconEntry("morango", "Morango", listOf("morango", "morangos", "fruta", "frutas")),
        IconEntry("melancia", "Melancia", listOf("melancia", "melancias", "fruta", "frutas")),
        IconEntry("abacaxi", "Abacaxi", listOf("abacaxi", "abacaxis", "fruta", "frutas", "ananás")),
        IconEntry("manga", "Manga", listOf("manga", "mangas", "fruta", "frutas")),
        IconEntry("limao", "Limão", listOf("limão", "limao", "limões", "limoes", "fruta", "frutas", "ácido")),
        IconEntry("pessego", "Pêssego", listOf("pêssego", "pessego", "fruta", "frutas")),
        IconEntry("cenoura", "Cenoura", listOf("cenoura", "cenouras", "legume", "legumes", "verdura", "hortaliça")),
        IconEntry("batata", "Batata", listOf("batata", "batatas", "legume", "legumes", "tubérculo")),
        IconEntry("cebola", "Cebola", listOf("cebola", "cebolas", "legume", "legumes", "tempero")),
        IconEntry("alho", "Alho", listOf("alho", "alhos", "legume", "legumes", "tempero")),
        IconEntry("tomate", "Tomate", listOf("tomate", "tomates", "legume", "legumes", "fruta")),
        IconEntry("alface", "Alface", listOf("alface", "alfaces", "verdura", "verduras", "folha", "salada", "hortaliça")),
        IconEntry("brocolis", "Brócolis", listOf("brócolis", "brocolis", "legume", "legumes", "verdura", "hortaliça")),
        IconEntry("milho", "Milho", listOf("milho", "espiga", "legume", "verdura", "cereal", "pipoca")),
        IconEntry("pimenta", "Pimenta", listOf("pimenta", "pimentas", "malagueta", "tempero", "condimento")),
        IconEntry("cogumelo", "Cogumelo", listOf("cogumelo", "cogumelos", "fungo", "ingrediente")),
        IconEntry("pao", "Pão", listOf("pão", "pao", "pães", "paes", "padaria", "panificação", "francês", "integral")),
        IconEntry("croissant", "Croissant", listOf("croissant", "padaria", "folhado", "pão", "pao")),
        IconEntry("bolo", "Bolo", listOf("bolo", "bolos", "cupcake", "confeitaria", "doce", "aniversário")),
        IconEntry("biscoito", "Biscoito", listOf("biscoito", "biscoitos", "bolacha", "bolachas", "cookie", "doce", "lanche")),
        IconEntry("chocolate", "Chocolate", listOf("chocolate", "chocolates", "doce", "barra", "bombom")),
        IconEntry("bala", "Bala", listOf("bala", "balas", "doce", "doces", "caramelo", "guloseima")),
        IconEntry("sorvete", "Sorvete", listOf("sorvete", "sorvetes", "gelato", "sobremesa", "doce", "casquinha")),
        IconEntry("queijo", "Queijo", listOf("queijo", "queijos", "frios", "laticínio", "fatiado", "mussarela")),
        IconEntry("ovo", "Ovo", listOf("ovo", "ovos", "clara", "gema", "cozinha", "ingrediente")),
        IconEntry("manteiga", "Manteiga", listOf("manteiga", "frios", "laticínio", "gordura", "padaria")),
        IconEntry("leite", "Leite", listOf("leite", "leites", "laticínio", "bebida", "caixa", "integral", "desnatado")),
        IconEntry("suco", "Suco", listOf("suco", "sucos", "bebida", "caixa", "fruta", "refresco", "néctar")),
        IconEntry("refrigerante", "Refrigerante", listOf("refrigerante", "refri", "bebida", "suco", "guaraná", "cola", "cupom", "canudo")),
        IconEntry("cafe", "Café", listOf("café", "cafe", "café em grãos", "cafe em graos", "grãos", "graos", "café em pó", "cafe em po", "café solúvel", "coado", "expresso", "espresso", "bebida quente", "xicara", "xícara", "bebida", "cafeína", "cafeina")),
        IconEntry("cha", "Chá", listOf("chá", "cha", "chás", "chas", "bebida quente", "ervas", "saquinho", "infusão", "chá_verde")),
        IconEntry("cerveja", "Cerveja", listOf("cerveja", "cervejas", "bebida", "álcool", "alcool", "lata", "garrafa", "chopp", "gelada")),
        IconEntry("vinho", "Vinho", listOf("vinho", "vinhos", "bebida", "álcool", "alcool", "taça", "taca", "tinto", "branco", "espumante")),
        IconEntry("whisky", "Whisky", listOf("whisky", "uísque", "uisque", "bebida", "álcool", "alcool", "dose", "destilado")),
        IconEntry("gelo", "Gelo", listOf("gelo", "gelinhos", "bebida", "congelado", "freezer", "refrescar")),
        IconEntry("talheres", "Talheres", listOf("talheres", "garfo", "faca", "colher", "mesa", "cozinha", "utensílio")),
        IconEntry("faca", "Faca", listOf("faca", "facas", "cutelo", "cozinha", "utensílio", "cortar")),
        IconEntry("sal", "Sal", listOf("sal", "tempero", "condimento", "cozinha", "sal refinado", "sal grosso")),
        IconEntry("azeite", "Azeite", listOf("azeite", "azeitona", "oliva", "óleo", "oleo", "condimento", "tempero")),
        IconEntry("pizza", "Pizza", listOf("pizza", "pizzas", "comida", "lanche", "delivery", "massa", "calabresa", "marguerita")),
        IconEntry("hamburguer", "Hambúrguer", listOf("hambúrguer", "hamburguer", "x-burger", "lanche", "comida", "fast food", "delivery")),
        IconEntry("batata_frita", "Batata frita", listOf("batata frita", "fritas", "lanche", "comida", "porção", "ao molho")),
        IconEntry("frango", "Frango", listOf("frango", "frangos", "ave", "carne", "assado", "peito", "coxa", "corte")),
        IconEntry("carne", "Carne", listOf("carne", "castanha", "carne de boi", "churrasco", "bife", "proteína")),
        IconEntry("corte_carne", "Corte de carne", listOf("carne", "corte", "bife", "picanha", "contrafilé", "alcatra", "churrasco", "açougue")),
        IconEntry("peixe", "Peixe", listOf("peixe", "peixes", "pescado", "frutos do mar", "proteína", "salmão", "tilápia")),
        IconEntry("camarao", "Camarão", listOf("camarão", "camarao", "camarões", "frutos do mar", "proteína", "pescado")),
        IconEntry("sushi", "Sushi", listOf("sushi", "comida japonesa", "japonês", "sashimi", "temaki", "arroz")),
        IconEntry("macarrao", "Macarrão", listOf("macarrão", "macarrao", "espaguete", "massa", "talharim", "penne", "parafuso")),
        IconEntry("arroz", "Arroz", listOf("arroz", "arroz branco", "arroz integral", "grão", "cereal", "comida", "base")),
        IconEntry("panela", "Panela", listOf("panela", "painel", "cozido", "sopa", "guisado", "cozinha", "utensílio")),
        IconEntry("frigideira", "Frigideira", listOf("frigideira", "panela", "fritar", "cozinha", "utensílio", "wok")),
        IconEntry("salada", "Salada", listOf("salada", "verdura", "folhas", "vegetais", "saudável", "prato")),
        IconEntry("mercado", "Carrinho de compras", listOf("mercado", "supermercado", "compras", "carrinho", "feira", "lista de compras", "cart")),
        IconEntry("sacolas", "Sacolas", listOf("sacola", "sacolas", "compras", "shopping", "loja", "bolsas", "presente")),
        IconEntry("pacote", "Pacote", listOf("pacote", "pacotes", "encomenda", "encomendas", "caixa", "entrega", "correio", "pedido", "desconhecido", "shipping", "volume")),
        IconEntry("presente", "Presente", listOf("presente", "presentes", "gift", "festa", "aniversário", "embrulho", "surpresa")),
        IconEntry("baloes", "Balões", listOf("balão", "balao", "balões", "baloes", "festa", "decoração", "aniversário")),
        IconEntry("festa", "Festa", listOf("festa", "confete", "comemoração", "celebração", "party", "aniversário")),
        IconEntry("detergente", "Detergente", listOf("detergente", "detergentes", "produto de limpeza", "limpeza", "sabão líquido", "sabao liquido", "lava-louças", "lava loucas", "lava roupas", "alvejante", "desinfetante", "higiene")),
        IconEntry("sabonete", "Sabonete", listOf("sabonete", "sabonetes", "sabão", "sabao", "barra", "higiene", "limpeza", "banho")),
        IconEntry("esponja", "Esponja", listOf("esponja", "esponjas", "limpeza", "cozinha", "louça", "louca", "banho")),
        IconEntry("vassoura", "Vassoura", listOf("vassoura", "vassouras", "limpeza", "varre", "faxina", "casa")),
        IconEntry("cesta", "Cesta", listOf("cesta", "cespa", "cesto", "compras", "piquenique", "organização", "frutas")),
        IconEntry("papel_higienico", "Papel higiênico", listOf("papel higiênico", "papel higienico", "higiênico", "higienico", "rolo", "banheiro", "limpeza")),
        IconEntry("lampada", "Lâmpada", listOf("lâmpada", "lampada", "lâmpadas", "lamparina", "luminária", "luminaria", "luminarias", "luz", "iluminação", "iluminacao", "ideia")),
        IconEntry("vela", "Vela", listOf("vela", "velas", "cera", "festa", "decoração", "romântico", "luz")),
        IconEntry("cama", "Cama", listOf("cama", "camas", "casal", "colchão", "colchao", "quarto", "dormitório", "móveis")),
        IconEntry("sofa", "Sofá", listOf("sofá", "sofa", "sofás", "poltrona", "sala", "móveis", "moveis", "estofado")),
        IconEntry("cadeira", "Cadeira", listOf("cadeira", "cadeiras", "assento", "sala", "escritório", "móveis")),
        IconEntry("chuveiro", "Chuveiro", listOf("chuveiro", "banho", "ducha", "banheiro", "higiene", "água")),
        IconEntry("banheira", "Banheira", listOf("banheira", "banho", "banheiro", "relaxar", "água", "spa")),
        IconEntry("vaso", "Vaso sanitário", listOf("vaso", "sanitário", "sanitario", "vaso sanitário", "banheiro", "privada", "toalete")),
        IconEntry("casa", "Casa", listOf("casa", "lar", "residência", "residencia", "moradia", "doméstico", "domestico", "imóvel")),
        IconEntry("casa_jardim", "Casa com jardim", listOf("casa com jardim", "jardim", "casa", "quintal", "grama", "lar", "residência")),
        IconEntry("porta", "Porta", listOf("porta", "portas", "entrada", "acesso", "maçaneta", "fechadura")),
        IconEntry("camiseta", "Camiseta", listOf("camiseta", "camiseta", "camisa", "roupa", "vestuário", "t-shirt", "blusa", "algodão")),
        IconEntry("calca", "Calça", listOf("calça", "calca", "calças", "calcas", "jeans", "roupa", "vestuário", "bermuda")),
        IconEntry("vestido", "Vestido", listOf("vestido", "vestidos", "roupa", "vestuário", "moda", "festa")),
        IconEntry("tenis", "Tênis", listOf("tênis", "tenis", "sapato", "calçado", "calcado", "esportivo", "corrida", "running")),
        IconEntry("sapato", "Sapato", listOf("sapato", "sapatos", "salto", "calçado", "calcado", "scarpin", "bota")),
        IconEntry("sandalia", "Sandália", listOf("sandália", "sandalia", "chinelo", "calçado", "calcado", "verão")),
        IconEntry("chapeu", "Chapéu", listOf("chapéu", "chapeu", "chapéus", "acessório", "moda", "praia", "sol")),
        IconEntry("bone", "Boné", listOf("boné", "bone", "bonés", "acessório", "moda", "esporte")),
        IconEntry("luvas", "Luvas", listOf("luvas", "luva", "inverno", "acessório", "mão", "proteção")),
        IconEntry("casaco", "Casaco", listOf("casaco", "jaqueta", "blazer", "inverno", "roupa", "frio", "agasalho")),
        IconEntry("meias", "Meias", listOf("meias", "meia", "roupa", "pé", "calçado", "algodão")),
        IconEntry("carteira", "Carteira", listOf("carteira", "bolsa", "porta-moedas", "porta moedas", "dinheiro", "acessório")),
        IconEntry("bolsa", "Bolsa", listOf("bolsa", "bolsas", "handbag", "acessório", "moda", "feminina")),
        IconEntry("mochila", "Mochila", listOf("mochila", "mochilas", "escolar", "viagem", "bagagem", "estudante", "backpack")),
        IconEntry("oculos", "Óculos", listOf("óculos", "oculos", "grau", "armação", "armacao", "visão", "acessório")),
        IconEntry("anel", "Anel", listOf("anel", "aneis", "anéis", "aliança", "alianca", "joia", "joias", "ouro", "prata")),
        IconEntry("coroa", "Coroa", listOf("coroa", "realeza", "rainha", "rei", "princesa", "fantasia", "joia")),
        IconEntry("livro", "Livro", listOf("livro", "livros", "leitura", "romance", "didático", "didatico", "literatura", "papelaria")),
        IconEntry("caderno", "Caderno", listOf("caderno", "cadernos", "agenda", "escola", "matéria", "materia", "papelaria", "anotações")),
        IconEntry("lapis", "Lápis", listOf("lápis", "lapis", "escrever", "desenhar", "escola", "papelaria", "material escolar")),
        IconEntry("caneta", "Caneta", listOf("caneta", "canetas", "esferográfica", "esferografica", "escrever", "papelaria", "azul")),
        IconEntry("pincel", "Pincel", listOf("pincel", "pincéis", "pinceis", "pintura", "arte", "aquarela", "papelaria")),
        IconEntry("regua", "Régua", listOf("régua", "regua", "medição", "medicao", "escola", "desenho", "papelaria")),
        IconEntry("tesoura", "Tesoura", listOf("tesoura", "tesouras", "cortar", "papelaria", "costura", "escola")),
        IconEntry("clipe", "Clipe", listOf("clipe", "clipes", "paperclip", "papel", "escritório", "papelaria")),
        IconEntry("calendario", "Calendário", listOf("calendário", "calendario", "data", "agenda", "mês", "mes", "planejamento", "evento")),
        IconEntry("organizador", "Organizador", listOf("organizador", "fichário", "fichario", "divisórias", "pastas", "escritório", "arquivo")),
        IconEntry("pasta", "Pasta", listOf("pasta", "pastas", "arquivo", "escritório", "documento", "papelaria")),
        IconEntry("prancheta", "Prancheta", listOf("prancheta", "clipboard", "lista", "tarefas", "checklist", "escritório", "organização")),
        IconEntry("memo", "Memo", listOf("memo", "anotação", "anotacao", "bloco de notas", "notas", "lista", "lembrete", "papelaria")),
        IconEntry("documento", "Documento", listOf("documento", "documentos", "pergaminho", "papel", "contrato", "arquivo", "escritório")),
        IconEntry("grafico", "Gráfico", listOf("gráfico", "grafico", "planilha", "finanças", "financas", "relatório", "estatística", "dados")),
        IconEntry("dinheiro", "Dinheiro", listOf("dinheiro", "orçamento", "orcamento", "valores", "finanças", "financas", "poupança", "economia", "grana")),
        IconEntry("cartao", "Cartão", listOf("crédito", "credito", "débito", "debito", "cartão", "cartao", "pagamento", "banco", "plástico")),
        IconEntry("recibo", "Recibo", listOf("recibo", "nota fiscal", "comprovante", "cupom", "fiscal", "pagamento", "conta")),
        IconEntry("banco", "Banco", listOf("banco", "agência", "agencia", "caixa", "financeiro", "dinheiro", "investimento")),
        IconEntry("mala", "Mala", listOf("mala", "malas", "bagagem", "viagem", "maleta", "rodinha", "aeroporto")),
        IconEntry("exame", "Exame", listOf("exame", "teste", "laboratório", "laboratorio", "tubo de ensaio", "sangue", "saúde", "saude")),
        IconEntry("seringa", "Seringa", listOf("seringa", "seringas", "vacina", "injeção", "injecao", "agulha", "hospital", "saúde")),
        IconEntry("remedio", "Remédio", listOf("remédio", "remedio", "remédios", "remedios", "medicamento", "medicamentos", "dipirona", "comprimido", "comprimidos", "pílula", "pilula", "pílulas", "farmacia", "farmácia", "analgésico", "analgesico", "ibuprofeno", "paracetamol", "dor", "febre", "caixa de farmácia")),
        IconEntry("curativo", "Curativo", listOf("curativo", "curativos", "band-aid", "bandaid", "adesivo", "machucado", "primeiros socorros", "farmácia")),
        IconEntry("dente", "Dente", listOf("dente", "dentes", "dental", "odontológico", "odontologico", "escova", "saúde bucal")),
        IconEntry("osso", "Osso", listOf("osso", "ossos", "cachorro", "pet", "brinquedo", "ração", "racao")),
        IconEntry("cadeira_rodas", "Cadeira de rodas", listOf("cadeira de rodas", "acessibilidade", "deficiência", "deficiencia", "mobilidade", "inclusão")),
        IconEntry("agua", "Água potável", listOf("água", "agua", "potável", "potavel", "beber", "hidratação", "hidratacao", "sede", "filtro")),
        IconEntry("hospital", "Hospital", listOf("hospital", "clínica", "clinica", "saúde", "saude", "médico", "medico", "pronto-socorro", "farmácia")),
        IconEntry("escritorio", "Escritório", listOf("escritório", "escritorio", "empresa", "trabalho", "comercial", "sala", "prédio")),
        IconEntry("escola", "Escola", listOf("escola", "colégio", "colegio", "educação", "educacao", "aula", "estudante", "universidade", "faculdade")),
        IconEntry("loja", "Loja", listOf("loja", "lojas", "comércio", "comercio", "shopping", "department store", "varejo", "compras")),
        IconEntry("industria", "Fábrica", listOf("fábrica", "fabrica", "indústria", "industria", "produção", "producao", "galpão")),
        IconEntry("mapa", "Mapa", listOf()),
        IconEntry("notebook", "Notebook", listOf("notebook", "laptop", "computador", "pc", "portátil", "portatil", "informática", "informatica", "trabalho", "estudo", "setup")),
        IconEntry("gpu", "Placa de vídeo", listOf("placa de vídeo", "placa de video", "gpu", "rtx", "rtx 5070", "rtx 4070", "rtx 4060", "nvidia", "amd", "radeon", "geforce", "vídeo", "video", "computador", "desktop", "pc", "monitor", "hardware", "gabinete")),
        IconEntry("impressora", "Impressora", listOf("impressora", "impressoras", "imprimir", "papel", "tinta", "toner", "escritório", "periférico")),
        IconEntry("teclado", "Teclado", listOf("teclado", "teclados", "digitar", "computador", "periférico", "mecânico", "membrana")),
        IconEntry("mouse", "Mouse", listOf("mouse", "mouses", "ratinho", "computador", "periférico", "sem fio", "gamer")),
        IconEntry("celular", "Celular", listOf("celular", "celulares", "iphone", "iphone 17", "iphone 16", "iphone 15", "smartphone", "telefone", "android", "motorola", "samsung", "galaxy", "apple", "mobile", "capinha")),
        IconEntry("celular_novo", "Celular novo", listOf("celular novo", "iphone", "smartphone", "telefone", "troca", "novo", "mobile", "upgrade")),
        IconEntry("telefone", "Telefone", listOf("telefone", "telefones", "fixo", "ligar", "ligação", "ligacao", "comunicação", "comunicacao")),
        IconEntry("antena", "Antena", listOf("antena", "satélite", "satelite", "sinal", "internet", "rede", "comunicação", "wi-fi")),
        IconEntry("altofalante", "Alto-falante", listOf("alto-falante", "alto falante", "caixa de som", "som", "áudio", "audio", "música", "speaker")),
        IconEntry("lupa", "Lupa", listOf("lupa", "lupas", "pesquisa", "buscar", "investigar", "aumentar", "zoom", "lente")),
        IconEntry("camera", "Câmera", listOf("câmera", "camera", "câmeras", "cameras", "fotografia", "foto", "filmar", "registrar")),
        IconEntry("tv", "Televisão", listOf("televisão", "televisao", "tv", "televisor", "tela", "sala", "entretenimento", "smart tv")),
        IconEntry("radio", "Rádio", listOf("rádio", "radio", "rádios", "notícias", "noticias", "música", "som", "comunicação")),
        IconEntry("fone", "Fone de ouvido", listOf("fone", "fones", "headphone", "headset", "áudio", "audio", "música", "bluetooth")),
        IconEntry("microfone", "Microfone", listOf("microfone", "microfones", "mic", "gravar", "som", "voz", "karaokê")),
        IconEntry("violao", "Violão", listOf("violão", "violao", "guitarra", "violinos", "instrumento", "música", "corda")),
        IconEntry("videogame", "Videogame", listOf("videogame", "video game", "jogo", "jogos", "game", "gamer", "console", "playstation", "xbox", "nintendo", "controle")),
        IconEntry("joystick", "Joystick", listOf("joystick", "controle", "controle de videogame", "game", "gamer", "jogo", "analógico")),
        IconEntry("quebra_cabeca", "Quebra-cabeça", listOf("quebra-cabeça", "quebra cabeca", "puzzle", "jogo", "brinquedo", "infantil", "peça")),
        IconEntry("filmadora", "Filmadora", listOf("filmadora", "câmera de vídeo", "camera de video", "vídeo", "video", "filmar", "cinema")),
        IconEntry("cachorro", "Cachorro", listOf("cachorro", "cachorros", "cão", "cao", "caes", "cães", "dog", "pet", "puppy", "filhote", "ração", "racao", "ração para cachorro", "racao para cachorro", "comida de cachorro", "comida de cao")),
        IconEntry("gato", "Gato", listOf("gato", "gatos", "gatinho", "felino", "animal", "pet", "miau")),
        IconEntry("coelho", "Coelho", listOf("coelho", "coelhos", "coelhinho", "animal", "páscoa", "pascoa", "pet")),
        IconEntry("hamster", "Hamster", listOf("hamster", "hamsters", "roedor", "animal", "pet", "gaiola")),
        IconEntry("passaro", "Pássaro", listOf("pássaro", "passaro", "pássaros", "ave", "aves", "animal", "pia", "silvestre")),
        IconEntry("peixe_tropical", "Peixe tropical", listOf("peixe tropical", "peixe", "aquário", "aquario", "animal", "mar")),
        IconEntry("tartaruga", "Tartaruga", listOf("tartaruga", "tartarugas", "jabuti", "animal", "réptil", "reptil", "lento")),
        IconEntry("porco", "Porco", listOf("porco", "porcos", "leitão", "leitao", "animal", "fazenda", "suíno", "suino", "carne")),
        IconEntry("vaca", "Vaca", listOf("vaca", "vacas", "boi", "gado", "animal", "fazenda", "leite", "carne")),
        IconEntry("cavalo", "Cavalo", listOf("cavalo", "cavalos", "égua", "egua", "animal", "fazenda", "equitação", "sela")),
        IconEntry("panda", "Panda", listOf("panda", "pandas", "animal", "chinês", "chines", "bambu")),
        IconEntry("leao", "Leão", listOf("leão", "leao", "leões", "leoes", "animal", "selva", "felino", "juba")),
        IconEntry("coruja", "Coruja", listOf("coruja", "corujas", "ave", "animal", "noite", "sabedoria")),
        IconEntry("borboleta", "Borboleta", listOf("borboleta", "borboletas", "inseto", "jardim", "animal", "leve")),
        IconEntry("patas", "Patas", listOf("patas", "pata", "patinha", "pegada", "pet", "cachorro", "gato", "animal")),
        IconEntry("poodle", "Cachorro poodle", listOf("poodle", "cachorro", "cão", "cao", "pet", "animal", "estimacao")),
        IconEntry("carro", "Carro", listOf("carro", "carros", "automóvel", "automovel", "veículo", "veiculo", "transporte", "passeio", "sedan")),
        IconEntry("taxi", "Táxi", listOf("táxi", "taxi", "carro", "transporte", "corrida", "aplicativo", "uber")),
        IconEntry("onibus", "Ônibus", listOf("ônibus", "onibus", "transporte", "coletivo", "viagem", "rodoviária", "linha")),
        IconEntry("caminhao", "Caminhão", listOf("caminhão", "caminhao", "caminhões", "caminhoes", "entrega", "frete", "mudança", "mudanca", "transportadora")),
        IconEntry("bicicleta", "Bicicleta", listOf("bicicleta", "bicicletas", "bike", "bicicleta ergométrica", "ergometrica", "pedalar", "transporte", "rodinha")),
        IconEntry("moto", "Moto", listOf("moto", "motocicleta", "motocicletas", "transporte", "piloto", "capacete")),
        IconEntry("trem", "Trem", listOf("trem", "trens", "locomotiva", "ferrovia", "trilho", "transporte", "viagem", "estação")),
        IconEntry("aviao", "Avião", listOf("avião", "aviao", "aviões", "voo", "passagem", "viagem", "transporte", "aeroporto", "aéreo")),
        IconEntry("navio", "Navio", listOf("navio", "navios", "cruzeiro", "barco", "mar", "transporte", "viagem", "porto")),
        IconEntry("foguete", "Foguete", listOf("foguete", "foguetes", "espaço", "espaco", "lançamento", "lancamento", "brinquedo", "festa")),
        IconEntry("futebol", "Futebol", listOf("futebol", "bola", "bola de futebol", "campo", "esporte", "jogo", "copa")),
        IconEntry("basquete", "Basquete", listOf("basquete", "bola de basquete", "esporte", "bola", "quadra", "jogo")),
        IconEntry("volei", "Vôlei", listOf("vôlei", "volei", "bola", "esporte", "quadra", "rede", "jogo")),
        IconEntry("musculacao", "Musculação", listOf("musculação", "musculacao", "academia", "halteres", "peso", "treino", "esporte", "exercício")),
        IconEntry("corrida", "Corrida", listOf("corrida", "correr", "esporte", "treino", "academia", "atletismo")),
        IconEntry("trofeu", "Troféu", listOf("troféu", "trofeu", "taça", "taca", "prêmio", "premio", "campeão", "campeao", "esporte", "competição")),
        IconEntry("medalha", "Medalha", listOf("medalha", "medalhas", "premiação", "premiacao", "primeiro lugar", "esporte", "conquista")),
        IconEntry("skate", "Skate", listOf("skate", "skates", "skatista", "esporte", "rua", "manobra")),
        IconEntry("paleta", "Paleta de pintura", listOf("paleta", "pintura", "arte", "cores", "tinta", "desenho", "artista")),
        IconEntry("sol", "Sol", listOf("sol", "ensolarado", "dia", "verão", "verao", "calor", "luz", "clima")),
        IconEntry("lua", "Lua", listOf("lua", "luar", "noite", "sono", "dormir", "clima")),
        IconEntry("estrela", "Estrela", listOf("estrela", "estrelas", "favorito", "avaliação", "avaliacao", "nota", "qualidade", "noite")),
        IconEntry("globo", "Globo", listOf()),
        IconEntry("bussola", "Bússola", listOf("bússola", "bussola", "direção", "direcao", "orientação", "orientacao", "viagem", "navegação")),
        IconEntry("sino", "Sino", listOf("sino", "sinos", "sino", "notificação", "notificacao", "alerta", "aviso", "campainha", "lembrete")),
        IconEntry("caixa_ferramentas", "Caixa de ferramentas", listOf("caixa de ferramentas", "ferramentas", "toolbox", "oficina", "reparo", "manutenção")),
        IconEntry("chave_inglesa", "Chave inglesa", listOf("chave inglesa", "chave", "ferramenta", "reparo", "oficina", "mecânica", "conserto")),
        IconEntry("martelo", "Martelo", listOf("martelo", "marreta", "ferramenta", "oficina", "construção", "prego")),
        IconEntry("parafuso", "Parafuso", listOf("parafuso", "parafusos", "porca", "ferramenta", "fixação", "oficina", "prego")),
        IconEntry("extintor", "Extintor", listOf("extintor", "extintor de incêndio", "incendio", "fogo", "segurança", "emergência")),
        IconEntry("ferramentas", "Ferramentas", listOf("ferramentas", "martelo", "chave", "reparo", "conserto", "oficina", "manutenção")),
        IconEntry("cadeado", "Cadeado", listOf("cadeado", "trancado", "segurança", "seguranca", "senha", "proteção", "bloqueado")),
        IconEntry("chave", "Chave", listOf("chave", "chaves", "acesso", "segurança", "seguranca", "abrir", "porta")),
        IconEntry("escudo", "Escudo", listOf("escudo", "proteção", "protecao", "segurança", "seguranca", "defesa")),
        IconEntry("pilha", "Pilha", listOf("pilha", "pilhas", "bateria", "baterias", "energia", "eletrônica", "eletronica")),
        IconEntry("tomada", "Tomada", listOf("tomada", "plugue", "carregador", "energia", "eletricidade", "fio", "cabo")),
        IconEntry("lanterna", "Lanterna", listOf("lanterna", "lanternas", "luz", "pilha", "acampamento", "emergência")),
        IconEntry("ursinho", "Ursinho", listOf("ursinho", "urso de pelúcia", "pelúcia", "pelucia", "brinquedo", "presente", "infantil")),
        IconEntry("barbeador", "Barbeador", listOf("barbeador", "barbeador", "aparelho de barbear", "lâmina", "lamina", "gilete", "barbear", "higiene")),
        IconEntry("tijolo", "Tijolo", listOf("tijolo", "tijolos", "construção", "construcao", "obra", "alvenaria", "material")),
        IconEntry("obra", "Obra", listOf("obra", "construção", "construcao", "canteiro", "engenharia", "prédio", "predio")),
    )

    val icons: List<IconEntry> get() = entries
    val size: Int get() = entries.size
    private val entriesById: Map<String, IconEntry> = entries.associateBy { it.id }
    private val normalizedNames: Map<String, List<String>> = entries.associate { entry ->
        entry.id to (listOf(entry.name) + entry.keywords).map(::normalize).filter { it.isNotEmpty() }
    }

    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        val builder = StringBuilder(decomposed.length)
        var lastSpace = true
        for (ch in decomposed) {
            if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
            val lower = ch.lowercaseChar()
            if (lower in 'a'..'z' || lower in '0'..'9') {
                builder.append(lower)
                lastSpace = false
            } else if (!lastSpace) {
                builder.append(' ')
                lastSpace = true
            }
        }
        return builder.toString().trim()
    }

    fun normalizeText(text: String): String = normalize(text)

    fun isValidId(id: String): Boolean =
        id.length in 1..40 && ID_REGEX.matches(id) && entriesById.containsKey(id)

    fun isValidIconId(id: String?): Boolean = id == null || isValidId(id)

    fun byId(id: String?): IconEntry? = id?.let { entriesById[it] }

    fun entry(id: String?): IconEntry? = byId(id)

    fun fallback(): IconEntry = entriesById[FALLBACK_ID] ?: entries.first()

    private fun containsPhrase(haystack: String, needle: String): Boolean {
        if (needle.isEmpty() || haystack.length < needle.length) return false
        val padded = " $haystack "
        return padded.contains(" $needle ")
    }

    private fun score(query: String, entry: IconEntry): Int {
        if (query.isEmpty()) return 0
        var best = 0
        val candidates = normalizedNames[entry.id].orEmpty()
        for (candidate in candidates) {
            if (candidate.isEmpty()) continue
            val score = when {
                candidate == query -> 10_000 + candidate.length
                containsPhrase(query, candidate) -> 6_000 + candidate.length * 10
                containsPhrase(candidate, query) -> 3_000 + query.length * 10
                else -> {
                    val qTokens = query.split(' ').filter { it.length >= 2 && it !in STOPWORDS }.toSet()
                    val cTokens = candidate.split(' ').filter { it.length >= 2 && it !in STOPWORDS }.toSet()
                    val common = qTokens.intersect(cTokens).size
                    // Evita casar por uma palavra genérica solta em frases desconhecidas.
                    if (common == 0 || qTokens.isEmpty() || common * 2 < qTokens.size) 0 else 100 + common * 25
                }
            }
            if (score > best) best = score
        }
        return best
    }

    /** Melhor correspondência pelo nome ou sinônimos; `null` quando nada casa. */
    fun match(text: String): IconEntry? {
        val query = normalize(text)
        if (query.isEmpty()) return null
        var bestEntry: IconEntry? = null
        var bestScore = 0
        for (entry in entries) {
            val score = score(query, entry)
            if (score > bestScore) {
                bestScore = score
                bestEntry = entry
            }
        }
        return bestEntry
    }

    /** ID automático para um texto; usa o pacote como fallback seguro. */
    fun matchId(text: String): String = match(text)?.id ?: FALLBACK_ID

    fun automaticId(name: String): String = matchId(name)

    fun resolve(iconId: String?, name: String): IconEntry =
        byId(iconId?.takeIf(::isValidId)) ?: match(name) ?: fallback()

    fun resolveId(iconId: String?, name: String): String = resolve(iconId, name).id

    /** Busca manual no seletor: sem acentos, por nome e sinônimos; relevância primeiro. */
    fun search(query: String): List<IconEntry> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return entries
        return entries.map { it to score(normalized, it) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<IconEntry, Int>> { it.second }.thenBy { normalize(it.first.name) })
            .map { it.first }
    }
}
