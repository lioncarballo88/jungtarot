-- Jung Tarot: blog articles
-- Public read-only content: anyone can read published articles; writes happen only
-- from the SQL editor or with the service role. Safe to re-run.

create table if not exists public.articles (
  id uuid primary key default gen_random_uuid(),
  slug text not null unique,
  title text not null,
  excerpt text not null,
  body_markdown text not null,
  concept_tags text[] not null default '{}',
  published boolean not null default false,
  published_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists articles_published_idx on public.articles (published_at);

alter table public.articles enable row level security;

drop policy if exists "articles_select_published" on public.articles;
create policy "articles_select_published" on public.articles
  for select using (published = true);

-- Seed: the eight approved articles, published one minute apart in reading order.
insert into public.articles (slug, title, excerpt, body_markdown, concept_tags, published, published_at)
values
(
  'el-tarot-como-espejo',
  $t$El tarot como espejo: por qué esta app no adivina$t$,
  $e$Las cartas no conocen tu futuro. Conocen símbolos que llevan siglos describiendo tu presente. Esta app los usa como espejo, no como bola de cristal.$e$,
  $b$Un espejo no inventa tu cara. Se limita a mostrarte lo que ya está ahí, desde un ángulo que tú solo no puedes ver. Eso, y no otra cosa, es lo que hace el tarot en esta aplicación.

Aquí ninguna carta sabe qué va a pasarte. No hay destino escrito en el mazo ni un futuro que descifrar. Lo que hay son **22 imágenes arquetípicas** que la cultura lleva siglos usando para hablar de lo que nos pasa por dentro: el impulso de empezar, la autoridad, la crisis, la noche, el regreso. Cuando una de esas imágenes cae frente a ti y algo se mueve, no es magia: es reconocimiento.

La lectura que genera la app teje esas imágenes en una narrativa y la conecta con los conceptos de Jung: la Sombra, el Ánima, el Self, el proceso de individuación. Su trabajo no es darte respuestas cerradas, sino dejarte **una pregunta abierta** que valga la pena cargar unos días. Por eso cada lectura termina preguntando, no sentenciando.

## Lo que esta app no hará nunca

No te va a decir si aceptes ese trabajo, si vuelvas con esa persona o qué número jugar. No diagnostica, no predice y no decide por ti. Si alguna vez una lectura parece hacer alguna de esas cosas, desconfía de la lectura, no de tu criterio.

El tarot como espejo exige algo a cambio: honestidad. El espejo devuelve lo que le pones enfrente. Si llegas dispuesto a mirarte, las cartas tienen mucho que mostrarte. Si llegas buscando que te digan lo que quieres oír, solo verás el marco.$b$,
  array['individuacion'],
  true,
  now()
),
(
  'como-preguntar',
  $t$Cómo preguntar: la pregunta que la carta sí puede responder$t$,
  $e$«¿Me va a ir bien?» cierra el espejo. «¿Qué está en juego para mí en esto?» lo abre. Aprende a formular la pregunta que el tarot puede trabajar.$e$,
  $b$La mitad de una buena lectura se decide antes de sacar la primera carta: está en la pregunta. Y la mayoría de las preguntas que traemos de fábrica están hechas para cerrarla.

Las preguntas de sí o no («¿me conviene?, ¿va a funcionar?, ¿me quiere?») le piden a la carta un veredicto. Como la carta no adivina, el veredicto no llega, y la lectura se siente vacía. No es que el tarot haya fallado: es que se le pidió lo único que no puede dar.

## La misma duda, otra pregunta

Fíjate en la diferencia:

- «¿Me va a ir bien en el trabajo?» → **«¿Qué está en juego para mí en este trabajo?»**
- «¿Debo terminar esta relación?» → **«¿Qué parte de mí se juega en esta relación?»**
- «¿Voy a salir de esta crisis?» → **«¿Qué me está pidiendo esta crisis que todavía no escucho?»**

La pregunta abierta no busca un resultado: busca **el ángulo que no estás viendo**. Eso sí puede darlo un símbolo.

Tres hábitos que mejoran cualquier tirada. Primero, una sola tema por lectura: si mezclas trabajo, amor y dinero, la narrativa se dispersa. Segundo, usa la pausa de respiración de la app en serio: la pregunta se formula mejor con la mente quieta que con la ansiedad fresca. Tercero, escribe tu pregunta tal como la formulaste. Cuando la lectura termine y la app te deje su pregunta de cierre, tu bitácora guardará las dos: la que trajiste y la que te llevas. Ahí, en ese contraste, suele estar lo importante.$b$,
  array['individuacion'],
  true,
  now() + interval '1 minute'
),
(
  'la-sombra',
  $t$La Sombra: lo que las cartas no te dicen de ti$t$,
  $e$Jung llamó Sombra a todo lo que eres y no quieres mirar. Las cartas «oscuras» del mazo no anuncian desgracias: señalan exactamente ahí.$e$,
  $b$Jung le puso un nombre preciso a algo que todos intuimos: la **Sombra** es todo lo que somos y no queremos ser. La rabia que nos avergüenza, la envidia que negamos, el deseo que no encaja con la imagen que damos al mundo. No desaparece por no mirarla: se guarda en el fondo y desde ahí actúa, en forma de reacciones desproporcionadas, juicios durísimos contra otros y sabotajes que no nos explicamos.

Por eso en el tarot no hay cartas malas. Hay cartas que señalan a la Sombra. **El Diablo** no anuncia un enemigo externo: muestra la atadura que ya conoces y sigues alimentando. **La Luna** no predice engaños: ilumina la zona donde prefieres no distinguir. **El Arcano Sin Nombre** no trae muerte: pregunta qué parte de ti ya terminó y sigues cargando.

Cuando una de estas cartas aparece en tu tirada, la lectura no te está acusando de nada. Está haciendo lo que hace un buen espejo: mostrar el ángulo ciego. La reacción incómoda que provocan es, casi siempre, la confirmación de que tocaron el punto.

Integrar la Sombra no significa obedecerla ni celebrar todo lo que aparezca. Significa algo más sobrio y más difícil: **reconocer que también eres eso**, y decidir conscientemente qué hacer con ello. Lo que se reconoce pierde el poder de actuar a escondidas. Lo que se niega, lo conserva.

La próxima vez que una carta «oscura» te caiga en la mesa, prueba a cambiar la pregunta. No «¿qué me va a pasar?», sino «¿qué de mí está tratando de salir en esta imagen?». Esa es la pregunta para la que el tarot de Marsella fue hecho, aunque sus grabadores de 1760 no tuvieran la palabra para decirlo.$b$,
  array['sombra'],
  true,
  now() + interval '2 minutes'
),
(
  'individuacion-el-viaje',
  $t$Individuación: el viaje que recorre cada tirada$t$,
  $e$Esta app se llama Tarot de Individuación por una razón: los 22 arcanos, del Loco al Mundo, dibujan el mapa del viaje que Jung describió como volverse uno mismo.$e$,
  $b$Jung llamó **individuación** al proceso de volverse quien uno es. No volverse perfecto, ni exitoso, ni siquiera mejor según el criterio de otros: volverse *completo*. Integrar lo que fuimos educados para esconder, reconciliar los opuestos que nos habitan y dejar de vivir únicamente desde el personaje que mostramos al mundo.

Es un viaje, y como todo viaje tiene geografía. El tarot de Marsella la dibuja en sus 22 arcanos, en orden: **El Loco** parte sin mapa, impulsado por una energía que no sabe nombrar. En el camino encuentra las figuras que nos forman —la intuición de **La Papisa**, la creación de **La Emperatriz**, la estructura de **El Emperador**, la ley interior de **El Papa**— y luego las pruebas que nos desarman: la elección de **El Enamorado**, la noche de **La Luna**, la caída de **La Torre**, el corte del **Arcano Sin Nombre**. Al final del recorrido, **El Mundo** muestra a una figura danzando en el centro de su propia vida, rodeada pero no atrapada. Ese es el Self del que habla Jung: no un trofeo, un centro.

Nadie recorre ese mapa una sola vez ni en línea recta. Lo recorremos por episodios, y a veces estamos en La Torre a los veinte años y otra vez a los cincuenta.

## Qué tiene que ver con tu tirada

Cada lectura de esta app es una fotografía de un tramo de ese viaje: dónde estás parado ahora, qué quedó atrás, qué viene empujando. Por eso las posiciones de las tiradas hablan de pasado, presente y futuro sin prometer nada: no describen lo que te pasará, describen **desde dónde estás mirando**.

Cuando hagas una tirada, pregúntate en qué estación del viaje estás. La respuesta honesta a esa pregunta vale más que cualquier predicción.$b$,
  array['individuacion', 'self'],
  true,
  now() + interval '3 minutes'
),
(
  'sincronicidad',
  $t$Sincronicidad: cuando la carta «acierta» sin magia$t$,
  $e$Jung y el físico Wolfgang Pauli le dieron un nombre a esa coincidencia que parece hecha a medida. Entenderla cambia la manera de leer cualquier tirada.$e$,
  $b$Una paciente de Jung le contaba un sueño en el que recibía un escarabajo de oro, cuando algo golpeó la ventana del consultorio. Jung abrió y atrapó un escarabajo dorado, un insecto rarísimo en esa época del año en Zúrich. Se lo entregó: «Aquí está su escarabajo». La coincidencia rompió la coraza racional de la paciente y su tratamiento, estancado durante meses, empezó a moverse.

Jung dedicó años, junto al físico y premio Nobel **Wolfgang Pauli**, a pensar ese tipo de eventos. Los llamó **sincronicidad**: coincidencias significativas que no están conectadas por causa y efecto, sino por sentido. No es que el universo mande mensajes; es que hay momentos en los que lo de adentro y lo de afuera riman, y la rima se siente.

## Por qué la carta «acierta»

Cada vez que una carta parece describir tu situación con precisión imposible, está ocurriendo algo parecido. La carta salió al azar —en esta app el mazo se baraja sin que nadie elija por ti—, pero tu mente no la recibe al azar: la lee desde tu momento exacto. El símbolo es amplio; tu situación le da el filo. El «acierto» no lo fabrica la carta ni lo fabricas tú: nace del encuentro.

Esto no es una prueba de nada sobrenatural, y conviene decirlo sin rodeos. Es algo más útil que una prueba: es **una herramienta de atención**. La sincronicidad no te dice qué es verdad; te señala dónde mirar. Lo que encuentres al mirar ya es trabajo tuyo.

La próxima tirada, observa el instante en que una carta «te hable». No lo expliques ni lo descartes. Anótalo en tu bitácora con la pregunta de cierre. Los patrones de tu vida rara vez se anuncian a gritos: suelen rimar bajito, como ese golpe en la ventana.$b$,
  array['sincronicidad'],
  true,
  now() + interval '4 minutes'
),
(
  'anima-y-animus',
  $t$Ánima y Ánimus: las figuras que te hablan en las cartas$t$,
  $e$Todos llevamos dentro figuras femeninas y masculinas que piensan, sienten y deciden por su cuenta. El mazo las retrató hace siglos: Papisa, Emperatriz, Mago, Papa.$e$,
  $b$Jung observó que la psique no habla con una sola voz. En cada hombre actúa una figura interior femenina, el **Ánima**; en cada mujer, una figura interior masculina, el **Ánimus**. No son roles ni estereotipos de género: son las partes de nosotros que quedaron del otro lado de la educación recibida —lo que a un hombre le enseñaron a no sentir, lo que a una mujer le enseñaron a no afirmar— y que siguen vivas, opinando desde adentro.

El tarot de Marsella retrató esas figuras mucho antes de que tuvieran nombre. **La Papisa** guarda un libro que no muestra: es la voz que sabe en silencio y gesta antes de actuar. **La Emperatriz** crea y nombra: la inteligencia que convierte impulso en obra. **El Mago** inicia, juega, pone la primera pieza sobre la mesa. **El Papa** bendice y pone límite: la autoridad interior que distingue lo que vale de lo que no.

Ninguna de estas cartas describe a una persona de tu vida, aunque la tentación de leerlas así sea grande. Cuando aparecen, la lectura de esta app las trata como lo que son en el espejo: **partes tuyas pidiendo la palabra**.

## Una manera de escucharlas

Si en tu tirada cae La Papisa en el obstáculo, la pregunta no es «¿qué mujer me bloquea?», sino «¿qué sé yo, en silencio, que no me estoy permitiendo saber?». Si cae El Mago en el resultado, no es «llegará un hombre hábil», sino «¿qué puedo empezar con lo que ya tengo sobre la mesa?».

El trabajo de individuación consiste, en buena medida, en dejar de proyectar estas figuras afuera —en la pareja, en el jefe, en el destino— y empezar a conversar con ellas adentro. Las cartas llevan siglos prestando los rostros para esa conversación.$b$,
  array['anima'],
  true,
  now() + interval '5 minutes'
),
(
  'leer-el-marsella-jodorowsky',
  $t$Leer el Marsella sin adivinar: la vía de Jodorowsky$t$,
  $e$Para Jodorowsky el tarot de Marsella no es un oráculo de bolsillo: es un lenguaje visual completo. Así se lee un mazo que no trae significados de fábrica.$e$,
  $b$Cuando Alejandro Jodorowsky restauró el tarot de Marsella junto a Philippe Camoin, heredero de la imprenta que guardaba los moldes originales, no estaba decorando un mazo viejo. Estaba recuperando un **lenguaje**. Su tesis, desarrollada en *La vía del tarot*, es que el Marsella no fue hecho para adivinar: es una estructura simbólica completa, una especie de mandala impreso, que se lee como se lee un idioma y no como se consulta un horóscopo.

Por eso la restauración cuidó detalles que parecen caprichos y no lo son. Los numerales volvieron a su forma aditiva —**IIII, VIIII, XIIII, XVIIII**— porque así los imprimía la tradición marsellesa y así los usa esta app. Los colores recuperaron su código: el azul, el rojo, el amarillo y el verde no decoran, significan. Y las miradas de los personajes volvieron a importar: en el Marsella, *hacia dónde mira una figura es media lectura*.

## Leer es mirar

En esta vía, una carta no «significa» una frase memorizada. Se mira: qué sostiene cada mano, qué pisa cada pie, qué se esconde detrás del velo, qué número la ordena en el viaje. El Enamorado no «es» el amor: es un joven entre dos mujeres y un arquero sobre su cabeza, y la lectura nace de esa escena concreta puesta frente a tu pregunta concreta.

El mazo que usa esta aplicación es el de **Nicolas Conver, impreso en Marsella en 1760**: el clásico del que parten casi todas las restauraciones, incluida la de Jodorowsky, y cuyas imágenes son hoy de dominio público. Cuando hagas una tirada, tómate diez segundos antes de leer el texto y mira la carta de verdad. La lectura que genera la app empieza exactamente ahí: en la imagen, no en una lista de significados.$b$,
  array['jodorowsky'],
  true,
  now() + interval '6 minutes'
),
(
  'el-arcano-sin-nombre',
  $t$El Arcano Sin Nombre: por qué la XIII no anuncia muerte$t$,
  $e$Es la única carta del mazo sin nombre, y la más temida. En la tradición de Marsella su guadaña no siega personas: siega lo que ya estaba muerto.$e$,
  $b$En el tarot de Marsella hay una sola carta que no trae nombre. Las demás anuncian el suyo en la franja inferior —Le Bateleur, La Lune, Le Monde—, pero la **XIII** deja el espacio vacío. Por eso esta app la llama como la llama la tradición: **El Arcano Sin Nombre**. El silencio es parte del diseño: hay experiencias que primero se atraviesan y solo después se pueden nombrar.

Lo que la imagen muestra es un esqueleto con una guadaña caminando por un campo donde yacen restos de todos los rangos: coronas y huesos comunes mezclados en la misma tierra. La lectura ingenua ve una amenaza. La tradición de Marsella ve otra cosa: una **cosecha**. La guadaña no corta vidas al azar; corta lo que ya cumplió su ciclo, como se corta el trigo maduro para que el campo vuelva a servir.

Jodorowsky la lee como la carta de la transformación más profunda del mazo, casi una revolución interior: el momento en que una identidad entera —un oficio, un vínculo, una versión de ti— deja de sostenerse y cae, aunque tú sigas aferrado a sus restos. En lenguaje de Jung es el mismo punto: la muerte de una identidad caduca es la condición para que algo nuevo tenga dónde nacer. El Arcano Sin Nombre y la Sombra se tocan aquí: buena parte de lo que cae era material que llevábamos años sin mirar.

## Si te sale en una tirada

No es un presagio y no anuncia la muerte de nadie. Es una pregunta con filo: **¿qué en tu vida ya terminó y sigues cargando como si estuviera vivo?** Respóndela por escrito en tu bitácora, con la pregunta de cierre de la lectura al lado. De las 22 cartas del viaje, esta es la que más se resiste a la primera lectura y la que más da en la segunda.

El campo de la XIII, si te fijas, no está vacío ni quemado: está labrado. Lo que la carta promete no es un final. Es suelo limpio.$b$,
  array['jodorowsky', 'sombra'],
  true,
  now() + interval '7 minutes'
)
on conflict (slug) do nothing;
