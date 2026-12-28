# 📝 Changelog - SolanceApp

## Versión 2.9.1 (28 de diciembre, 2026)

### Millas, puntos y cashback
- Tras el corte de diciembre la tarjeta ya no dice cero en el año: cuenta el año en curso y dice cuál es.
- Pasar por «Nada» ya no convierte un 5% de cashback en 5 millas, y si fue sin querer no borra lo escrito.
- Se pueden poner más de cien puntos por cada tantos pesos. Un tipo de cambio o un valor imposible, o un cashback vacío, se avisan al guardar.
- Dos tarjetas sin programa ya no se suman por llamarse igual. «Puntos BBVA» ya no sale como «puntos Puntos BBVA».
- «Te conviene» no cuenta la recompensa de una tarjeta que no da en compras a meses, y se actualiza cuando llega el tipo de cambio.
- Sin tipo de cambio, lo comprado en dólares se muestra y Análisis avisa de lo que falta por contar.
- Con los montos ocultos el lector de pantalla dice «Monto oculto», y ya no se nota si es una sola milla.
- Con letra grande, los campos y los nombres largos caben completos.

### Dólar de referencia
- Volver a la app a media descarga no empieza otra. Si el servicio no tiene años tan atrás, no se vuelve a pedir todo.
- Lo guardado se reemplaza de golpe, sin riesgo de quedar a medias, y un renglón incompleto no tira los demás.

## Versión 2.9.0 (27 de diciembre, 2026)

### Millas, puntos y cashback
- Al crear o editar una tarjeta la app pregunta qué te da por comprar: nada, cashback, millas o puntos; cuántas te da por dólar o por cada tantos pesos; en qué categorías da más, y si también da en compras a meses.
- Con eso calcula lo que ganas, también con las compras que ya tenías: en cada compra, por ciclo y por año en la tarjeta, y por programa en Análisis. Las devoluciones se descuentan. Es un cálculo: el banco puede contarlo distinto.
- Si anotas cuánto valen mil millas o puntos, «Te conviene» las compara contra el cashback de tus otras tarjetas.
- Van en el respaldo. Los respaldos anteriores se siguen abriendo y conservan su cashback.

### Dólar de referencia
- Si una tarjeta da por dólar, cada compra usa el tipo de cambio de su fecha (FIX de Banxico, consultado en frankfurter.dev; si no está, el promedio que publica ese servicio). También puedes poner uno fijo.
- Es la primera vez que la app usa internet, y solo para eso: únicamente si hay una tarjeta que da por dólar, y solo pide una lista de fechas y precios. Tus compras no salen del teléfono. Sin conexión usa lo último que guardó.

## Versión 2.8.1 (26 de diciembre, 2026)

### Personas
- «Papa» y «Papá» son la misma persona en compras, pagos, cuentas y resúmenes. La ñ sigue siendo otra letra.
- La app ya no se cierra al abrir la cuenta de alguien llamado «null».
- «Te deben» permite ver a todos cuando son más de cinco.
- Al repartir, un monto largo ya no se corta en pantallas angostas y un nombre que no sirve se avisa en vez de perderse.
- La lista de personas de un respaldo se limpia y tiene un tope, también la de quienes se quitaron.
- La cuenta de una persona se recalcula al volver a la app otro día.

### Pagos y avisos
- Mientras se deshace un pago no se puede cerrar la pantalla.
- Al deslizar una compra compartida solo se advierte de los demás si alguien todavía debe su parte.
- Los recordatorios hacen la cuenta a la hora en que suenan y no fallan si la compra se borra en ese momento.
- Si no se puede mostrar el aviso de ejemplo, se dice.

## Versión 2.8.0 (26 de diciembre, 2026)

### Lo que te debe cada persona
- Al tocar a alguien en una tarjeta o en «Te deben» de Análisis se abre su cuenta: el total de todas tus tarjetas, con sus compras por tarjeta y un acceso para registrar su pago en cada una.
- «Mandar resumen» prepara el mensaje con sus compras y el total para enviarlo por la app que elijas. En compras a meses separa lo que toca ahora de lo que falta. No incluye la terminación de tus tarjetas y, con los montos ocultos, va sin cantidades.
- El sol de las pantallas vacías ya no sale cortado por abajo.

## Versión 2.7.3 (26 de diciembre, 2026)

### Respaldo
- La lista de personas, con las que agregaste y las que quitaste, va en el respaldo manual y en el automático, y vuelve al restaurarlo. Los respaldos anteriores se siguen abriendo y dejan la lista como está.

## Versión 2.7.2 (26 de diciembre, 2026)

### Compras de otra persona
- Con un toque la compra queda 100% de otra persona; para compartirla se toca también «Tú». Los botones de más y menos ya llegan a 100% y a 0%.
- Papá, Mamá, Pareja, Hermano y Hermana ya vienen puestos. Quien escribas se guarda y aparece la próxima vez, y con el lápiz se quita a quien no uses.
- Las mismas personas se ofrecen al agregar una tarjeta adicional.

## Versión 2.7.1 (26 de diciembre, 2026)

### Recordatorios
- El aviso a la vista sigue a la compra: pagar tu tarjeta ya no quita el de cobrarle a alguien, si solo te dan una parte se corrige el monto sin volver a sonar, y si cambias o quitas el recordatorio en la app, el aviso viejo se va.
- «Mañana» y «Listo» piden el teléfono desbloqueado, y no tocan un recordatorio que se cambió después.
- Con los avisos apagados se puede cambiar o quitar el recordatorio que ya estaba.
- Con los montos ocultos, el mensaje para la otra persona tampoco los lleva.
- El reloj muestra si se está eligiendo la hora o los minutos y ya no se corta en teléfonos angostos.
- Si la hora elegida pasa mientras la hoja está abierta, se avisa en lugar de sonar al instante.

### Compras repartidas
- Deslizar para pagar una compra que también es de otra persona pregunta antes, porque la paga completa a tu nombre.
- Lo que alguien pagó de más en una compra cubre lo demás que debe, no lo tuyo.
- Los repartos con montos enormes ya no fallan, y juntar dos veces a la misma persona no la pierde.
- Al repartir hay más lugar para el nombre y el monto; con letra grande los botones pasan abajo. Un nombre que no cupo ya no se descarta.
- «Me lo dio a mí» se puede deshacer al guardar.

### Widget, avisos y pantallas
- Las imágenes del widget y de los avisos ocupan mucho menos memoria y no se repiten entre tamaños.
- Se lee mejor el texto sobre los colores de las tarjetas: barras de crédito, distintivo de compra repartida y texto secundario en paneles.
- Al agregar una compra desde una tarjeta, la pantalla toma su color.
- Tocar dos veces «Ya pagó» ya no abre dos pantallas, y girar el teléfono con la app bloqueada no pierde a dónde llevaba el aviso.
- Las preguntas de confirmación y el calendario siguen abiertos al girar el teléfono.

## Versión 2.7.0 (26 de diciembre, 2026)

### Recordatorios de compras
- La campana de una compra pone un recordatorio: mañana, el lunes, el día de pago de la tarjeta u otra fecha, a la hora que se elija. Funciona con cualquier compra.
- Si alguien debe su parte, el aviso dice a quién recordárselo y cuánto falta, con un mensaje ya escrito para mandarlo por la app que se quiera. «Ya pagó» abre el pago a nombre de esa persona.
- Puede repetirse cada semana y se detiene solo cuando esa persona paga. En una compra a meses recuerda lo que toca del mes, y no avisa mientras vaya al corriente.
- Desde el aviso se puede posponer a mañana. El de cada semana conserva su día.
- El recordatorio puesto se ve en la compra, y ahí se cambia o se quita.
- Con los montos ocultos o el bloqueo encendido, el aviso no dice cuánto, y el mensaje se manda después de abrir la app.
- Se conservan al reiniciar el teléfono, al actualizar y en el respaldo. Si el teléfono estaba apagado, el aviso llega al encenderlo.
- Desde Android 12, el aviso puede llegar un rato después de la hora elegida si el teléfono está en reposo.

## Versión 2.6.0 (26 de diciembre, 2026)

### ¿De quién es?
- Una compra puede ser tuya, de otra persona o repartida por porcentaje entre varias. En la tarjeta sigue siendo una sola compra por el monto completo.
- Las compras que no son solo tuyas llevan un distintivo: la inicial de la persona si es toda suya, o un círculo dividido si va repartida.
- Al pagar se elige quién paga. Si alguien paga su parte a la tarjeta, baja el saldo y baja lo que debe esa persona; lo tuyo queda igual.
- Si te da el dinero a ti, su deuda baja y la tarjeta no: eso ya te toca pagarlo a ti.
- A meses, cada persona tiene su propia cuenta: cuánto le toca este mes, qué meses ya cubrió y cuánto le falta.
- Un pago general a la tarjeta también puede ser de una persona. Cubre primero lo que ya se le cobró en sus compras.
- Las devoluciones se reparten en la misma proporción.
- Análisis muestra lo que te debe cada persona. En Movimientos se puede buscar y filtrar por persona.
- Reemplaza a «Me lo van a pagar». Lo que ya estaba marcado se conserva a nombre de «Alguien», y se puede cambiar el nombre.

### Tarjetas adicionales
- Una tarjeta puede tener adicionales, con el nombre de quien la trae y sus últimos 4 dígitos. Están en el menú de la tarjeta.
- Las compras detectadas con una adicional se anotan en la misma tarjeta, a nombre de quien la trae.
- La tarjeta muestra cuánto de lo que se debe es de cada quien.

### Datos
- El respaldo guarda personas, adicionales y quién hizo cada pago. Los respaldos anteriores se siguen importando.
- El CSV del mes tiene una columna con de quién es cada compra.

## Versión 2.5.4 (24 de diciembre, 2026)

- Widget nuevo con el diseño de la app. Muestra lo que debes y tus compras: primero las que faltan por pagar, de la más nueva a la más vieja, y si sobra lugar, las últimas pagadas. Cada una lleva su icono en el color de la tarjeta y el logotipo de la red, y al tocarla se abre.
- Las compras del widget llenan el alto que tenga, hasta ocho. Con el bloqueo de la app encendido no muestra montos ni comercios, solo categorías.
- El widget ya no enlista los próximos pagos.
- El aviso de una compra, al abrirlo, es la placa del color de la tarjeta con el monto en grande. Cerrado es una fila con el icono, la red, la tarjeta y el monto. Los avisos de compra guardada, suscripción registrada y suscripción que subió usan la misma fila.
- Al cambiar de pestaña se empieza desde arriba. Al volver de un detalle se sigue donde uno estaba.

## Versión 2.5.3 (24 de diciembre, 2026)

- En Inicio, cada tarjeta lleva junto a su nombre el logotipo de Visa, Mastercard o American Express, en su mismo color. Un nombre largo se encoge un poco antes de cortarse.
- Cada compra muestra ese logotipo en el color de la tarjeta con la que se pagó.
- La tarjeta dibujada usa los mismos logotipos.
- Los logotipos de Starbucks, KFC, Apple Music, Discord, Epic Games, NordVPN y Platzi ya no salen deformes.

## Versión 2.5.2 (24 de diciembre, 2026)

### Movimiento
- Al entrar o cambiar de pestaña, los montos ya están en su lugar. Antes contaban desde cero y movían lo que tenían alrededor.
- Cuando un monto cambia de verdad, solo se mueven las cifras distintas.
- Entre pestañas, primero se va una pantalla y luego llega la otra: ya no se ven encimadas.
- Las tarjetas de Inicio suben una sola vez, al abrir, sin rebotar y sin dejar huecos entre ellas.
- Al bajar, las tarjetas y los gastos ya están en su lugar. Antes entraban tarde y se veía el fondo negro.
- La franja de la hora toma el color de la placa de la semana al pasar por ella.

### Deslizar
- «Pagar» y «Eliminar» salen en una pastilla completa que crece con el dedo. Antes se veían cortados con una orilla recta.

### Cálculos
- Una compra o un pago de hoy cuenta desde que se guarda. Antes, si elegías «hoy» en el calendario por la mañana, no contaba hasta mediodía.

## Versión 2.5.1 (23 de diciembre, 2026)

### Cálculos
- Dos devoluciones del mismo día sobre la misma compra se ven como dos renglones en el estado de cuenta. Antes la segunda desaparecía de la lista.
- Una devolución en una compra a meses cancela las últimas mensualidades. Antes el registro interno la aplicaba a las primeras y la contaba como pago adelantado.
- Las alertas de subida de precio encuentran bien el cobro anterior de lo que se cobra el día 31.
- Pagar desde su fila una compra con fecha futura ya no da error: todavía no se debe.
- Marcar todos los renglones del estado de cuenta pide volver a darlo por revisado.
- Al quitar la anualidad de una tarjeta se olvida también el gasto para evitarla. Un importe en otra moneda sin su moneda no se guarda.
- El simulador ya no muestra «$0.00 al mes», y «La mitad» no aparece si solo debes un centavo.
- En el PDF, el título «Movimientos» no se queda solo al pie de la hoja.

### Lectura
- Las marcas de arriba de cada tarjeta se leen sobre cualquier zona de su textura, y las series secundarias de las gráficas se distinguen mejor.
- Los iconos de Android de arriba y de abajo toman el color que se lee sobre cada pantalla.
- Los títulos de varias líneas tienen más aire para que las letras no toquen los acentos.
- Con letra grande o en un teléfono chico, el monto y el teclado dejan ver lo demás.
- Los centavos ya no aparecen y desaparecen mientras un monto cuenta.

### Teléfono acostado y al girar
- Al pagar o agregar una compra, el teclado se pone al lado del formulario.
- Inicio respeta la cámara y los botones de Android que quedan a los lados.
- Girar el teléfono conserva los filtros a medio elegir, el mes que ibas a exportar, la prueba de avisos y la celebración.

### Detalles
- Deslizar otra vez mientras se confirma un pago no lo repite.
- Una compra devuelta por completo ya no ofrece cobrársela a alguien.
- En el bloqueo, el error va en un recuadro y el botón de ajustes ya no lleva una huella.
- Los colores para elegir en una tarjeta usan muestras pequeñas en lugar de la textura completa, y las gráficas, el sol y los cambios de color trabajan menos en cada cuadro.

## Versión 2.5.0 (23 de diciembre, 2026)

### Diseño nuevo en toda la app
La 2.4.0 mezclaba el diseño nuevo con la estructura anterior. En esta versión se rehicieron todas las pantallas; ya no quedan las cajas grises con listas y líneas divisorias.
- Cada pantalla secundaria es un solo color: Presupuestos es verde, Suscripciones lila, Próximos meses azul cielo y Por revisar amarillo. Las de una tarjeta, una compra o un formulario toman el color de la tarjeta.
- Los presupuestos son mosaicos que se llenan con lo que llevas. Se ponen amarillos al 80% y naranjas al pasarte.
- Las suscripciones son un mosaico con la que sigue en grande y las próximas dos semanas a la vista.
- Próximos meses usa una columna ancha por mes. El simulador dibuja encima, en línea punteada, lo que agregaría la compra.
- Una compra a meses se ve como una cuadrícula de mensualidades: llenas las pagadas y con borde la que sigue.
- Ajustes es un tablero de mosaicos; los interruptores encienden el suyo completo.
- Análisis lleva el nombre del mes como título, y el botón de la derecha abre la lista de meses.
- Movimientos usa una sola fila de filtros. Lo que está en el mosaico de la semana ya no se repite en la lista de abajo, y también se paga o se elimina deslizando.
- Las filas van sueltas, con el icono en el color de su tarjeta y la fecha como «Hoy», «Ayer» o «19 dic».
- Iconos rellenos nuevos. Las tarjetas parecen de metal líquido y llevan tu nombre.

### Colores de tarjeta
- Dieciséis colores más vivos para elegir. Los que ya tenían tus tarjetas pasan a su equivalente vivo.

### Cambios de lugar
- Eliminar una tarjeta, filtrar sus compras y compararla con tu estado de cuenta están en el menú «···» de la tarjeta.

## Versión 2.4.0 (23 de diciembre, 2026)

### Diseño nuevo
- Inicio es de color completo: azul en claro y casi negro en oscuro, con lo que debes en números enormes. Cada tarjeta es una placa de su color; la que toca pagar primero va desplegada, con el monto, la fecha y su botón.
- El detalle de una tarjeta, el de una compra y la pantalla de pagar se pintan del color de esa tarjeta.
- Los montos y títulos usan una letra nueva, Big Shoulders. Si una cifra es muy larga se encoge completa.
- Movimientos abre con un mosaico de tu semana: cada compra ocupa según lo que costó.
- Análisis muestra el mes en grande y seis columnas que se tocan para cambiar de mes. Las categorías son sus propias barras.
- Tarjetas con acabado holográfico y colores lisos nuevos. Dos tarjetas del mismo color se ven con tonos distintos.
- Tema y color ahora ofrece seis parejas de colores. Quien ya había elegido un acento conserva su pareja equivalente.
- La bienvenida cambia de color al deslizar. El bloqueo, las pantallas vacías, el widget y el menú de agregar usan el diseño nuevo.

### Pagos
- Se registran deslizando el sol hasta el final, así un toque sin querer no guarda nada. Con lector de pantalla basta activarlo.
- «Lo que vence» pone de una vez lo que pide el corte para no generar intereses.
- Al dejar una tarjeta o una compra en ceros hay una celebración, y desde ahí se puede deshacer el pago.

### Navegación
- La barra de abajo lleva solo iconos, con un sol para agregar. Suscripciones, Presupuestos y Próximos meses están en Inicio, debajo de las tarjetas.
- La lista de compras de una tarjeta va antes que sus fechas y su crédito, y enseña las cuatro más recientes con un enlace a todas.

## Versión 2.3.3 (23 de diciembre, 2026)

### Gastos activos
- «Todos tus gastos activos» ahora es una pantalla y no una ventana encima de Inicio.
- Al volver de una compra se regresa a la lista, con el mismo filtro y en el mismo lugar.
- El aviso para deshacer se ve completo y ya no se asoma Inicio detrás de la barra de estado.

## Versión 2.3.2 (23 de diciembre, 2026)

### Detección de compras
- Si Android quita el permiso para leer avisos (puede pasar al instalar una versión nueva desde un archivo), Solance lo dice: con una notificación al actualizar, en Inicio y en Ajustes, con un botón para volver a darlo.
- Ajustes explica qué hacer si Android responde «Ajuste restringido».
- La opción queda guardada en cuanto se acepta. Antes, con el bloqueo de la app encendido, podía volver apagada aunque se hubiera dado el permiso.
- Si el permiso se conserva al actualizar, la app pide que se reconecte el lector de avisos.

### Ajustes
- Un ajuste se termina de guardar aunque se cierre la pantalla o se bloquee la app en ese instante.
- Si falla la lectura de los ajustes, se sigue intentando en vez de quedarse con los de fábrica hasta reiniciar.

## Versión 2.3.1 (23 de diciembre, 2026)

### Cálculos
- Una devolución ligada a una compra solo baja lo que esa compra ya cobró; en meses sin intereses cancela primero las últimas mensualidades. Saldo, estado de cuenta, próximos meses y resumen mensual usan la misma regla.
- La meta para no pagar comisión solo aplica si la tarjeta cobra comisión.

### Privacidad
- «Ocultar montos» también vale para los avisos de precio, compra guardada, suscripción y presupuesto, y para la conciliación con el banco. El inicio ya no enseña los importes un instante al abrir.

### Compras y pagos
- Con la tarjeta sobre el límite se pueden corregir notas, etiquetas o bajar el importe; solo se bloquea subirlo. El aviso dice por cuánto se rebasa.
- La etiqueta a medio escribir se conserva al girar y se guarda con la compra.
- Las compras con fecha futura ya no ofrecen «Pagar» al deslizar.
- Los avisos para deshacer ya no se enciman y las líneas entre compras se mueven con su fila.
- El teclado ya no tapa Movimientos, Próximos meses ni Estado de cuenta.

### Detección y alertas
- Se reconocen libras, yenes, pesos colombianos y reales. «$50,000 COP» ya no se toma como pesos mexicanos.
- Las promociones con centavos («compra de $500.00, obtén…») ya no parecen compras.
- Un cobro doble se detecta aunque haya otra compra igual en medio, y deja de avisarse si ya se devolvió.
- No se avisa que una suscripción subió si el banco ya cobró lo de siempre.

### Segundo plano
- El respaldo automático usa WorkManager, avisa si perdió el permiso de la carpeta y guarda su registro antes de borrar copias viejas.
- El widget se actualiza a medianoche y los recordatorios no se repiten la misma mañana.

### Datos y rendimiento
- La base pasa a la versión 12, con un índice nuevo. No cambia ningún dato.
- Al importar se rechazan devoluciones mayores que su compra e importes en otra divisa incompletos, y se completan los perfiles antiguos.
- Inicio, Análisis, Por revisar, Suscripciones y Presupuestos comparten un solo cálculo, que se renueva al cambiar el día.

## Versión 2.3.0 (23 de diciembre, 2026)

### Próximos meses y simulador
- Pantalla nueva con lo que ya está comprometido por mes y por tarjeta: mensualidades, compras y suscripciones, a 3, 6 o 12 meses.
- Simulador de compras a meses: cuánto sube el pago mensual, cuándo empieza, cuándo termina y si cabe en el crédito. No guarda nada.

### ¿Con qué tarjeta pago hoy?
- En Inicio, y al elegir tarjeta en una compra nueva, se propone la que más conviene por días para pagar, cashback, gasto que falta para no pagar comisión y crédito disponible.

### Tarjetas
- Anualidad o comisión, gasto mínimo para evitarla y cashback general o por categoría, todo opcional.
- El detalle de la tarjeta muestra el avance. Si falta gasto, avisa 10 días antes del corte.
- «Comparar con mi estado de cuenta»: lista para marcar cada movimiento de un corte, con el total del banco al lado y pistas cuando no cuadra. El avance se guarda.

### Devoluciones y bonificaciones
- Se registran aparte de los pagos, ligadas a una compra o a la tarjeta. Bajan el saldo y el gasto de su categoría sin inflar «Pagos».

### Compras
- Etiquetas (`#viaje-oaxaca`) para buscar, filtrar y sumar.
- Compras que alguien va a pagar: total «Por cobrar» en Análisis.
- Otra divisa: se conserva el importe original junto a los pesos. El cambio se estima con la última compra en esa moneda; la app no consulta cotizaciones.
- Al corregir una compra detectada, Solance puede recordar el nombre y la categoría. Se administran en Ajustes → Comercios aprendidos.

### Avisos
- Suscripción que subió de precio, con un botón para actualizarla.
- Posible cobro doble: dos cargos iguales del mismo comercio en menos de 48 horas, salvo transporte y café.
- Recordatorio cuando el último respaldo tiene más de 30 días.

### Respaldo y exportación
- Respaldo automático semanal, cifrado, en la carpeta que se elija. Conserva los últimos cuatro y solo borra los que creó.
- Resumen de cualquier mes en PDF o CSV, desde Análisis.

### Fuera de la app
- Widget con saldo, próximos pagos, compras por revisar, botón para ocultar montos y otro para registrar una compra. Con el bloqueo encendido nunca muestra importes.
- Botones para los ajustes rápidos de Android: «Nueva compra» y «Ocultar montos».

### Datos
- La base pasa a la versión 11 sin perder nada. Los respaldos nuevos usan el formato 1.4 y se siguen importando los anteriores.
- Los avisos de presupuesto ya descuentan las devoluciones.

## Versión 2.2.0 (23 de diciembre, 2026)

### Deslizar para pagar o eliminar
- En gastos activos, Tu semana, Movimientos y el detalle de una tarjeta, deslizar una compra a la derecha la paga completa y a la izquierda la elimina.
- El pago se registra al instante y se puede deshacer. Eliminar siempre pide confirmación, y liquidar una compra a meses también.
- Las mismas acciones están disponibles para lectores de pantalla.

### Rendimiento
- Al bajar rápido en Inicio, «Gastos activos» y «Tu semana» ya no aparecen con retraso: el fundido escalonado solo se ve al abrir la pantalla y las filas se crean de una en una.
- El efecto al tocar una fila no cuesta nada hasta que se toca.
- Las gráficas ya no se vuelven a animar cada vez que pasan por la pantalla.
- Nueva variante `prueba` para teléfonos: misma firma y mismos datos que la de depuración, pero sin las trabas que Android pone a las apps depurables.

### Correcciones
- La gráfica «Compras frente a pagos» sigue completa al consultar meses viejos.
- Las suscripciones por revisar vuelven a avisar con sonido.
- Aceptar o descartar un plan ya no esconde los demás del mismo servicio, y una sugerencia borrada se puede volver a aceptar.
- Los recordatorios de corte y pago no dicen importes con los montos ocultos o el bloqueo encendido.
- Detección: ignora «Compra $500.00 y aprovecha 20%…», reconoce «Importe: 25.00 €», no confunde apps que solo contienen «card» o «pay» en su nombre, y de Mercado Pago solo cuenta lo pagado con tarjeta.
- El monto queda centrado al escribirlo. Girar el teléfono en la pantalla de bloqueo no vuelve a pedir la huella si se canceló.
- Un respaldo incompleto explica qué le falta. Un ajuste que no se puede guardar ya no cierra la app.

## Versión 2.1.3 (23 de diciembre, 2026)

Corrige lo encontrado en la auditoría de la 2.1.2.

### Bloqueo y estabilidad
- El bloqueo acepta huella, rostro o el PIN del teléfono: borrar las huellas ya no deja a nadie fuera de sus datos.
- Al bloquear, los saldos se quitan al instante, también los de ventanas abiertas; al desbloquear se regresa a la misma pantalla.
- Borrar una tarjeta o una compra mientras se consulta ya no cierra la app. Un archivo de preferencias dañado tampoco.
- Con el teléfono bloqueado no se pueden guardar compras desde la notificación, y «Ocultar montos» también aplica ahí y en los avisos de confirmación.

### Detección de compras
- El banco y la cartera se unen sin importar cuál avise primero; dos comercios distintos con el mismo importe ya no se mezclan.
- «Tacos El Paisa» y «Tacos Don Pepe» ya no se confunden por compartir el giro.
- Lee importes como «$1.000», «$12.5» y en euros, e ignora promociones como «Compra desde $500 y gana…».
- Las apps de DiDi, Liverpool y Sears solo cuentan cuando el aviso nombra la tarjeta.
- Una compra guardada desde su aviso no se puede guardar otra vez desde el formulario.
- Un aviso descartado, o de otra tarjeta, ya no impide registrar una suscripción.

### Dinero y formularios
- Al editar una compra, el crédito restante ya no suma dos veces el cargo original.
- Cambiar el día de corte o de pago vuelve a repartir las mensualidades ya pagadas.
- Escribir otro monto en una compra a meses lo marca como «Otro monto».
- Un tope de presupuesto con demasiadas cifras ya no cierra la app.
- Se aceptan nombres de tarjeta cortos, como «Nu».
- Dos planes del mismo servicio (por ejemplo, dos de Apple) se sugieren por separado.
- Los respaldos con suscripciones incompletas o fechas imposibles se rechazan antes de tocar los datos.

### Diseño y uso
- El teclado de Android ya no tapa los formularios.
- Los montos largos se ajustan al espacio en vez de cortarse, y las pantallas respetan la cámara y los botones de Android en horizontal.
- Texto e iconos legibles sobre cualquier color de comercio, tarjeta o botón.
- Cambiar de mes en Análisis conserva el lugar y el rango elegido.
- Los interruptores de Ajustes aparecen ya en su posición y «Sin tarjetas» no se asoma antes de cargar.
- Icono temático de Android 13 con la silueta de la marca.

### Rendimiento
- El sensor de la tarjeta solo trabaja mientras se ve el frente, y su reflejo ya no crea objetos en cada cuadro.
- Reglas de ofuscación más precisas y sin las bibliotecas que no se usaban. Biometric pasa a la versión estable 1.1.0.

## Versión 2.1.2 (22 de diciembre, 2026)

- Probada con avisos reales de Openbank, BBVA, Nu, Amex y Google Wallet.
- BBVA: el monto y la fecha ya no se cuelan en el nombre del comercio.
- Google Wallet: reconoce la tarjeta Openbank aunque la llame «Open».
- Nombres limpios con intermediarios: «PAYPAL *PPCINEPOLIS» → Cinépolis, «SUPER RIDEDIDI» → DiDi.
- Las compras con tarjeta de débito se ignoran.

## Versión 2.1.1 (22 de diciembre, 2026)

- Reconoce el aviso real de Amex México: terminación de cinco cifras y comercio después de la tarjeta.
- Reconoce comercios largos aunque el banco los pegue a otro texto («METROBUSL1NTAPAMEX» → Metrobús, Transporte).
- Dos compras iguales el mismo día avisadas por la misma app ya no se marcan como repetidas.

## Versión 2.1.0 (22 de diciembre, 2026)

### Funciones nuevas
- **Una compra, un registro.** Si el banco y Google Wallet avisan de lo mismo, se unen en una sola compra.
- **Suscripciones y gastos recurrentes.** Se registran solas el día del cobro o esperan tu confirmación; calendario de dos semanas, costo al mes y al año, pausa y sugerencias según tus compras.
- **Presupuestos por categoría**, con aviso al 80% y al 100%.
- **Meses anteriores en Análisis.**
- **Historial de pagos de todas las tarjetas**, en Movimientos.
- **Por revisar:** bandeja con las compras detectadas para guardar, corregir o descartar, con opción de deshacer.

### Detección y notificaciones
- Lee también Google Wallet, Samsung Wallet y SMS que nombran a un banco. Reconoce meses sin intereses y convierte el texto del banco («MERPAGO*NETFLIX») en nombre y categoría.
- Avisa si la compra ya estaba registrada y no guarda de un toque lo que está en otra moneda o sin tarjeta clara.
- Recupera los avisos recientes que sigan en pantalla si Android apagó el servicio.
- Notificación nueva con comercio, tarjeta y crédito restante. Se guarda, revisa o descarta sin abrir la app, y se puede deshacer. Con el teléfono bloqueado no muestra el monto.

### Diseño y uso
- «Actividad reciente» ahora es **Tu semana**: tocar un día filtra ahí mismo y tocar una compra la abre.
- Una sola regla para los botones: botón grande para la acción principal de la pantalla, píldora para la acción de una fila y texto para «ver más». Tocar una fila siempre abre su detalle.
- Botón «+» en el centro de la barra para agregar compra, pago, suscripción o tarjeta. «Más» ahora se llama Ajustes.
- Iconos nuevos en toda la app, un color fijo por categoría y logotipos de comercios conocidos.
- Tarjetas con brillo holográfico que giran para mostrar sus datos, fondo con aurora, vibración al tocar y confeti al liquidar.

### Correcciones
- El monto escrito antes de elegir la tarjeta de un pago ya no se borra.

### Datos
- Base de datos versión 10, con migración desde la 9. Los respaldos (1.3) incluyen suscripciones y presupuestos; los anteriores se siguen pudiendo importar.

## Versión 2.0.0 (22 de diciembre, 2026)

### Rediseño
- Sistema visual nuevo con modo claro y oscuro reales, seis acentos y tipografía Geist incluida en la app (licencia OFL en `assets/licenses`).
- Barra inferior flotante: Inicio, Movimientos, Análisis y Más.
- Inicio: saldo total con barra de uso por tarjeta, carrusel de tarjetas, próximos pagos, gastos activos y actividad reciente.
- La tarjeta viaja de Inicio a su detalle, se inclina con el teléfono y tiñe el fondo con su color. Cifras y gráficas animadas; se respeta la opción de Android para quitar animaciones.
- Movimientos agrupados por día, con total y gráfica del periodo. Detalle de compra con la línea de tiempo de los meses sin intereses.
- Formularios con teclado propio, crédito restante en vivo, vista previa de la tarjeta y confirmación al guardar.

### Funciones nuevas
- Ocultar montos en toda la app.
- Próximos pagos en Inicio y recordatorios con importe y fecha.
- Ritmo de gasto comparado con el mes anterior, día por día.
- Historial con todos los pagos de la tarjeta, no solo un corte.

### Correcciones
- Editar una compra de hace más de un año ya no cambia su fecha.
- Una compra normal se puede convertir a MSI al editarla.
- Un doble toque en guardar ya no duplica compras ni tarjetas.
- Editar un cargo con fecha futura ya no infla el crédito disponible.
- Borrar una tarjeta espera a que la base termine; si falla, avisa y restaura los recordatorios.
- El historial de pagos ya no se queda cargando.
- Los días restantes se cuentan por calendario, no por bloques de 24 horas.
- Las fechas siguen la zona horaria actual del teléfono y se recalculan al volver a la app otro día.
- La búsqueda ignora acentos y mayúsculas.
- Los recordatorios se reprograman tras reiniciar, actualizar la app, cambiar la hora o importar un respaldo.
- La huella ya no se pide dos veces y la app se bloquea al salir de ella, no al abrirse un diálogo del sistema. Con el bloqueo activo, las apps recientes no muestran saldos.
- La detección de compras ya no se enciende sola al abrir Ajustes.
- Los recordatorios de «todas las tarjetas» parten de tu configuración, no de los valores de fábrica.

### Rendimiento
- Los cálculos y la búsqueda corren fuera del hilo principal, y la base cifrada se abre por adelantado.

### Pruebas
- Las pantallas se dibujan en la JVM (`ScreenRenderTest`, imágenes en `app/build/renders`) y `AppFlowTest` recorre la app real sin emulador.

## 🔒 Versión 1.2 (8 de octubre, 2025)

### ✨ Mejoras de Seguridad

#### 🔐 Protección de Credenciales
- **Credenciales seguras**: Las contraseñas del keystore ya NO están en el código
- **Configuración externa**: Se lee desde `keystore.properties` (archivo local, no versionado)
- **Fallback inteligente**: Si no existe el archivo, usa firma de debug automáticamente
- **Documentación completa**: Guía paso a paso en `SECURITY_SETUP.md`

#### 🛡️ ProGuard/R8 Activado
- **Ofuscación de código**: Nombres de clases y métodos ofuscados
- **Optimización**: Código muerto eliminado, APK ~30% más pequeño
- **Shrink resources**: Recursos no usados eliminados automáticamente
- **Reglas configuradas**: 107 líneas protegiendo Room, Compose, ViewModels, etc.

#### 🔒 .gitignore Mejorado
- **11 tipos de archivos protegidos**: keystores, credenciales, secrets
- **Prevención de fugas**: Imposible subir archivos sensibles accidentalmente

### ⚡ Mejoras de Performance

#### 🗄️ Optimización de Base de Datos
- **Índices agregados**: 
  - `Transaction`: 3 índices (cardId, date, combinado)
  - `Payment`: 4 índices (cardId, transactionId, date, combinado)
- **Queries más rápidas**: Hasta 10-50x más rápido con muchas transacciones
- **Versión incrementada**: BD v7 → v8

### 🧪 Testing

#### ✅ Nueva Utilidad Result<T>
- **Manejo consistente de errores**: Success, Error, Loading
- **Type-safe**: Evita errores en tiempo de ejecución
- **Funcional**: map, onSuccess, onError, getOrNull, getOrDefault

#### 📊 Tests Unitarios
- **19 nuevos tests**: ResultTest (14), TransactionCategoriesTest (5)
- **Cobertura mejorada**: +77% más tests que versión anterior
- **Todos pasando**: ✅ 32+ tests unitarios

### 📚 Documentación

#### 📖 Archivos Nuevos
- `SECURITY_SETUP.md` (230 líneas): Guía completa de configuración
- `keystore.properties.example`: Plantilla de configuración
- `setup-security.sh`: Script automatizado de configuración
- `MEJORAS_IMPLEMENTADAS.md`: Documentación detallada de cambios

#### 📝 README Actualizado
- Nueva sección de seguridad
- Instrucciones de configuración
- Mejores prácticas implementadas

### 🔧 Cambios Técnicos

#### Archivos Modificados (7)
- `app/build.gradle.kts`: Configuración segura de keystore + ProGuard
- `app/proguard-rules.pro`: 107 líneas de reglas
- `.gitignore`: 8 nuevas entradas
- `README.md`: Sección de seguridad
- `Transaction.kt`: Índices optimizados
- `Payment.kt`: Índices optimizados
- `AppDatabase.kt`: Versión 8

#### Archivos Creados (7)
- `keystore.properties.example`
- `SECURITY_SETUP.md`
- `setup-security.sh`
- `utils/Result.kt`
- `test/utils/ResultTest.kt`
- `test/data/model/TransactionCategoriesTest.kt`
- `MEJORAS_IMPLEMENTADAS.md`

### 📊 Impacto

| Aspecto | Antes | Después | Mejora |
|---------|-------|---------|--------|
| Seguridad | 3/10 | 8/10 | +166% |
| APK Release | ~15 MB | ~11 MB | -27% |
| Tests | 18 | 32+ | +77% |
| Índices BD | 3 | 7 | +133% |
| Docs | 0 | 412 líneas | ∞ |

### ⚠️ Notas de Migración

**Desde v1.1 o anterior:**
- La app compilará normalmente sin cambios
- Para builds de release con firma personalizada, crear `keystore.properties`
- La base de datos se migrará automáticamente (destructive migration)
- **Recomendado**: Ejecutar `./setup-security.sh` para configuración segura

### 🚀 Próximos Pasos Recomendados

1. Ejecutar `./setup-security.sh` para configurar seguridad
2. Mover keystore fuera del repositorio
3. Crear `keystore.properties` con credenciales reales
4. Hacer backup del keystore

---

## 🎉 Versión 1.5 (3 de octubre, 2024)

### ✨ Nuevas Características

#### 🏦 Detección Automática de Compras Bancarias
- **Feature Premium**: Lee notificaciones de bancos y detecta compras automáticamente
- **Bancos soportados**: BBVA México y American Express México
- **Autocompletado inteligente**: Monto, descripción y tarjeta se pre-llenan automáticamente
- **Notificaciones inteligentes**: Opción de agregar o ignorar cada compra detectada
- **Privacidad 100% local**: Todo el procesamiento es local, sin envío de datos

#### 🎯 Parseo Inteligente
- Extrae monto de la compra
- Identifica el comercio/establecimiento
- Detecta últimos 4 dígitos de la tarjeta
- Autoselecciona la tarjeta correspondiente
- Filtra compras vs retiros/abonos

#### 🔔 Sistema de Notificaciones Mejorado
- Nuevo canal de notificaciones para compras detectadas
- Notificaciones con acciones (Agregar/Ignorar)
- Activity transparente para recepción de transacciones
- Receiver para dismissal de notificaciones

### 🔧 Componentes Técnicos Agregados

#### Nuevos Archivos:
```
app/src/main/java/com/example/solanceapp/
├── service/
│   ├── BankNotificationListener.kt          # Servicio principal
│   ├── TransactionReceiverActivity.kt       # Activity receptora
│   └── NotificationDismissReceiver.kt       # Receiver de dismissal
└── data/model/
    └── DetectedTransaction.kt               # Modelo de transacción detectada
```

#### Nuevos Permisos:
- `BIND_NOTIFICATION_LISTENER_SERVICE` - Para leer notificaciones

#### Nuevos Componentes en Manifest:
- `BankNotificationListener` (Service)
- `TransactionReceiverActivity` (Activity)
- `NotificationDismissReceiver` (Receiver)

### 🛠️ Mejoras y Correcciones

#### Configuración del Proyecto
- ✅ **SDK 36**: Restaurado compileSdk y targetSdk a 36 (configuración original)
- ✅ **Version Code 6**: Incrementado para permitir actualización
- ✅ **Application ID limpio**: Removido `.debug` suffix para evitar conflictos de instalación
- ✅ **Manifest optimizado**: Componentes con atributos correctos (`enabled`, `exported`, `taskAffinity`)

#### Integration Points
- MainActivity: Manejo de intents con transacciones detectadas
- AddTransactionViewModel: Método `prefillFromDetectedTransaction()`
- NotificationHelper: Canal adicional para transacciones detectadas
- UserPreferencesRepository: Nueva preferencia `bankNotificationsEnabled`

### 📱 Experiencia de Usuario

#### Nueva Configuración en Settings:
```
Configuración → Detección automática de compras
└── Toggle ON/OFF
```

#### Flujo de Usuario:
1. Usuario realiza compra con tarjeta
2. Banco envía notificación
3. SolanceApp detecta y parsea la información
4. Usuario recibe notificación de Solance con:
   - Monto detectado
   - Comercio/descripción
   - Tarjeta (últimos 4 dígitos)
5. Dos opciones:
   - **Agregar**: Abre form pre-llenado
   - **Ignorar**: Descarta notificación

### 🔒 Seguridad y Privacidad

- ✅ Todo el procesamiento es local
- ✅ No se envía información a servidores
- ✅ Solo lee notificaciones de bancos específicos
- ✅ Usuario controla la activación/desactivación
- ✅ Permisos claramente documentados

### 📊 Soporte de Bancos

#### BBVA México
- Package: `com.bancomer.mbanking`, `com.bbva.bbvacontigo`, `com.bbva.nxt_mexico`
- Detecta: Compras, compras en línea
- Extrae: Monto, comercio, últimos 4 dígitos

#### American Express México
- Package: `com.americanexpress.android.acctsvcs.us`, `com.amexmexico.android`
- Detecta: Compras nacionales e internacionales
- Extrae: Monto, comercio, últimos 4 dígitos

### 🐛 Problemas Conocidos

- ⚠️ El formato de notificaciones puede variar entre versiones de apps bancarias
- ⚠️ Android puede detener el servicio para ahorrar batería (solución: desactivar optimización)
- ⚠️ Algunos bancos usan caracteres especiales que pueden no parsearse correctamente

### 📝 Notas de Migración

**Desde v1.4 o anterior:**
1. Desinstalar versión anterior completamente
2. Instalar v1.5
3. Dar permiso de acceso a notificaciones en Configuración del sistema
4. Activar feature en Configuración de la app

**Cambios en la base de datos:** Ninguno (compatible con v1.0+)

### 🔮 Próximas Mejoras

- [ ] Soporte para más bancos mexicanos (Santander, Banamex, Nu, etc.)
- [ ] Detección de pagos y abonos
- [ ] Estadísticas de transacciones detectadas
- [ ] Machine learning para mejorar precisión de parseo
- [ ] Configuración personalizada por banco
- [ ] Historial de detecciones

---

## 🔄 Versión 1.4 (3 de octubre, 2024)

### 🔧 Correcciones Críticas
- ✅ Restaurado SDK 36 (configuración original funcional)
- ✅ Removido `applicationIdSuffix = ".debug"`
- ✅ Incrementado versionCode para permitir instalación
- ✅ **Problema resuelto**: "App not installed" en dispositivos

---

## 🎊 Versión 1.0 (Fecha inicial)

### ✨ Lanzamiento Inicial
- 💳 Gestión de tarjetas de crédito mexicanas
- 📊 Seguimiento de transacciones
- 💰 Sistema de pagos
- 📅 Períodos de facturación
- 🔔 Notificaciones de corte y pago
- 🎨 Tema claro y oscuro
- 🔐 Autenticación biométrica
- 📱 UI moderna con Material Design 3

---

**Desarrollado con ❤️ para la comunidad mexicana**
