// Example data for the dev mock (titles and synopses from the approved prototype). Dev only: this
// folder is never part of the build.

export interface MockChapter {
  id: number
  mangaId: number
  number: number
  read: boolean
  lastPageRead: number
  bookmark: boolean
  download: 'none' | 'queued' | 'downloading' | 'downloaded' | 'error'
  progress: number
  pages: number
  uploadDate: number
}

export interface MockManga {
  id: number
  title: string
  author: string
  sourceId: string
  status: 'unknown' | 'ongoing' | 'completed' | 'on_hiatus'
  genres: string[]
  description: string
  favorite: boolean
  dateAdded: number
  categoryIds: number[]
  hue: number
  chapters: MockChapter[]
  lastReadAt: number | null
}

export interface MockSource {
  id: string
  name: string
  lang: string
  kind: 'built-in' | 'built-in-dedicated' | 'extension' | 'extension-enhanced'
  challenge?: boolean
  pinned?: boolean
  slow?: boolean
  fail?: boolean
}

export const SOURCES: MockSource[] = [
  { id: '2499283573021220255', name: 'MangaDex', lang: 'es', kind: 'built-in', pinned: true },
  { id: '7234719187253641734', name: 'Comick', lang: 'en', kind: 'built-in' },
  { id: '1998944621602463790', name: 'MANGA Plus', lang: 'es', kind: 'built-in-dedicated' },
  { id: '9064882169246918586', name: 'Weeb Central', lang: 'en', kind: 'extension', pinned: true },
  { id: '4146344224513899730', name: 'TuMangaOnline', lang: 'es', kind: 'extension-enhanced' },
  { id: '6247824327199706550', name: 'Asura Scans', lang: 'en', kind: 'extension', challenge: true },
  { id: '5509224355268673176', name: 'Mangakakalot', lang: 'en', kind: 'extension', fail: true },
  { id: '3021898465103745337', name: 'NineManga', lang: 'es', kind: 'extension', slow: true },
]

export const CATEGORIES = [
  { id: 1, name: 'Leyendo', hidden: false },
  { id: 2, name: 'Pendientes', hidden: false },
  { id: 3, name: 'Terminados', hidden: false },
  { id: 4, name: 'Para releer', hidden: false },
  { id: 5, name: 'Archivo', hidden: true },
]

type Seed = [title: string, author: string, src: number, hue: number, cats: number[], total: number, read: number, page: number, status: MockManga['status'], genres: string[], desc: string]

const LIBRARY: Seed[] = [
  ['Sousou no Frieren', 'Kanehito Yamada, Tsukasa Abe', 0, 165, [1], 34, 21, 6, 'ongoing', ['Fantasía', 'Aventura', 'Drama'], 'La maga elfa del grupo que venció al Rey Demonio descubre, décadas después, que apenas conoció a sus compañeros. Vuelve a recorrer el mismo camino para entenderlos.'],
  ['Dungeon Meshi', 'Ryoko Kui', 0, 28, [3, 4], 30, 30, 0, 'completed', ['Fantasía', 'Cocina', 'Comedia'], 'Un grupo de aventureros sin dinero baja a la mazmorra comiéndose a los monstruos que encuentra. Cada capítulo es una receta y un paso más hacia el dragón.'],
  ['Witch Hat Atelier', 'Kamome Shirahama', 0, 262, [1], 26, 12, 9, 'ongoing', ['Fantasía', 'Magia'], 'Coco siempre quiso ser bruja y cree que no nació para ello, hasta que ve a un mago dibujar un hechizo y entiende cómo funciona de verdad la magia.'],
  ['Vinland Saga', 'Makoto Yukimura', 1, 208, [1], 38, 30, 0, 'ongoing', ['Histórico', 'Aventura', 'Drama'], 'Un chico islandés crece entre los mercenarios que mataron a su padre. Lo que empieza como venganza acaba siendo la búsqueda de una tierra sin guerra.'],
  ['Blue Period', 'Tsubasa Yamaguchi', 0, 212, [2], 30, 0, 0, 'ongoing', ['Arte', 'Drama', 'Escolar'], 'Un estudiante brillante y aburrido descubre la pintura y decide jugárselo todo a la escuela de arte más difícil de Japón.'],
  ['Yotsuba&!', 'Kiyohiko Azuma', 4, 112, [1, 4], 24, 17, 3, 'on_hiatus', ['Comedia', 'Cotidiano'], 'Yotsuba tiene cinco años, se acaba de mudar y todo le parece lo más increíble que ha visto nunca. Tiene razón casi siempre.'],
  ['Mushishi', 'Yuki Urushibara', 1, 138, [3, 5], 22, 22, 0, 'completed', ['Sobrenatural', 'Misterio'], 'Ginko viaja de pueblo en pueblo estudiando a los mushi, unos seres que no son ni plantas ni animales y que la mayoría de la gente no puede ver.'],
  ['Planetes', 'Makoto Yukimura', 1, 232, [3, 4], 26, 26, 0, 'completed', ['Ciencia ficción', 'Drama'], 'En 2075, una tripulación recoge basura espacial en órbita. Es un trabajo mal pagado, peligroso y lo más cerca que algunos estarán de las estrellas.'],
  ['Skip and Loafer', 'Misaki Takamatsu', 0, 48, [1], 22, 9, 0, 'ongoing', ['Escolar', 'Comedia', 'Cotidiano'], 'Una chica de pueblo con un plan de vida perfecto llega a un instituto de Tokio y el plan se tuerce el primer día. Le va mejor así.'],
  ['Haikyu!!', 'Haruichi Furudate', 2, 22, [5], 40, 40, 0, 'completed', ['Deportes', 'Voleibol'], 'Un rematador bajito y un colocador genial que no se soportan descubren que juntos son imparables.'],
  ['Spy × Family', 'Tatsuya Endo', 2, 338, [1], 32, 25, 11, 'ongoing', ['Comedia', 'Acción'], 'Un espía necesita una familia falsa para una misión. Adopta a una niña que lee mentes y se casa con una asesina. Ninguno sabe lo de los otros.'],
  ['Dandadan', 'Yukinobu Tatsu', 2, 305, [2], 36, 4, 0, 'ongoing', ['Acción', 'Sobrenatural', 'Comedia'], 'Ella cree en fantasmas y no en extraterrestres. Él, al revés. Los dos tienen razón y los dos están en problemas.'],
  ['Pluto', 'Naoki Urasawa', 1, 245, [], 20, 0, 0, 'completed', ['Ciencia ficción', 'Misterio'], 'Alguien está destruyendo a los siete robots más avanzados del mundo. Un detective, que es uno de ellos, investiga el caso.'],
  ['Kusuriya no Hitorigoto', 'Natsu Hyuuga, Nekokurage', 4, 128, [2], 28, 6, 0, 'ongoing', ['Histórico', 'Misterio'], 'Una boticaria acaba de criada en el palacio imperial y no puede evitar resolver, con venenos y deducción, lo que ocurre a su alrededor.'],
  ['Barakamon', 'Satsuki Yoshino', 3, 182, [2], 24, 0, 0, 'completed', ['Cotidiano', 'Comedia'], 'Un calígrafo de ciudad con mal genio es enviado a una isla remota. Los niños del pueblo deciden que su casa es la suya.'],
  ['Silver Spoon', 'Hiromu Arakawa', 3, 75, [1], 28, 14, 4, 'completed', ['Escolar', 'Cotidiano'], 'Un chico de ciudad huye a un instituto agrícola en Hokkaido pensando que será fácil. Hay que levantarse a las cuatro.'],
  ['A Sign of Affection', 'suu Morishita', 0, 322, [2], 22, 2, 0, 'ongoing', ['Romance', 'Cotidiano'], 'Yuki es sorda y su mundo es pequeño y cómodo, hasta que un chico que viaja por todas partes le habla en el tren.'],
]

/** What the sources "have": [title, source index, author, hue, chapters]. */
export const CATALOG: [string, number, string, number, number][] = [
  ['Sousou no Frieren', 0, 'Kanehito Yamada, Tsukasa Abe', 165, 34],
  ['Ao no Hako', 0, 'Kouji Miura', 205, 28],
  ['Medalist', 0, 'Tsurumaikada', 190, 24],
  ['Frieren', 1, 'Kanehito Yamada, Tsukasa Abe', 150, 34],
  ['Dungeon Meshi', 1, 'Ryoko Kui', 28, 30],
  ['Blue Lock', 1, 'Muneyuki Kaneshiro, Yusuke Nomura', 222, 36],
  ['Witch Watch', 1, 'Kenta Shinohara', 285, 26],
  ['Blue Box', 2, 'Kouji Miura', 200, 28],
  ['Kaiju No. 8', 2, 'Naoya Matsumoto', 95, 30],
  ['Akane-banashi', 2, 'Yuki Suenaga, Takamasa Moue', 350, 26],
  ['Witch Watch', 2, 'Kenta Shinohara', 285, 26],
  ['Skip & Loafer', 3, 'Misaki Takamatsu', 48, 22],
  ['Blue Period', 3, 'Tsubasa Yamaguchi', 212, 30],
  ['Medalist', 3, 'Tsurumaikada', 190, 24],
  ['Sousou no Frieren', 4, 'Kanehito Yamada, Tsukasa Abe', 165, 33],
  ['Blue Lock', 4, 'Muneyuki Kaneshiro, Yusuke Nomura', 222, 35],
  ['Kaiju No. 8', 4, 'Naoya Matsumoto', 95, 29],
]

let nextChapterId = 1000

export function makeChapters(mangaId: number, total: number, read: number, page: number, hue: number, downloaded: boolean): MockChapter[] {
  const now = Date.now()
  return Array.from({ length: total }, (_, i) => ({
    id: nextChapterId++,
    mangaId,
    number: i + 1,
    read: i < read,
    lastPageRead: i === read ? page : 0,
    bookmark: false,
    download: downloaded && i >= read && i < read + 2 ? 'downloaded' : 'none',
    progress: 0,
    pages: 14 + ((hue + i) % 7),
    uploadDate: now - (total - i) * 7 * 86_400_000,
  }))
}

export function seedLibrary(): MockManga[] {
  const now = Date.now()
  return LIBRARY.map(([title, author, src, hue, cats, total, read, page, status, genres, desc], i) => {
    const id = i + 1
    return {
      id,
      title,
      author,
      sourceId: SOURCES[src].id,
      status,
      genres,
      description: desc,
      favorite: true,
      dateAdded: now - (i + 1) * 86_400_000 * 3,
      categoryIds: cats,
      hue,
      chapters: makeChapters(id, total, read, page, hue, i % 3 === 0),
      lastReadAt: read || page ? now - i * 3_600_000 : null,
    }
  })
}
