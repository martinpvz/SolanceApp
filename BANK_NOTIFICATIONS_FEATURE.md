# Detección de compras

Solance lee los avisos de bancos, carteras y SMS bancarios, reconoce las compras y las deja listas para guardar. Nada se registra sin que lo confirmes y nada de lo que lee sale del teléfono.

## Cómo se activa

En **Ajustes → Detección de compras → Leer avisos de compras**. Android pide permiso de acceso a notificaciones la primera vez. Ahí mismo están «Por revisar», «Ver un aviso de ejemplo» y «Probar con un texto».

## Qué hace

1. Llega un aviso con una compra.
2. Solance obtiene monto, comercio, categoría, tarjeta y meses sin intereses.
3. Muestra una notificación con **Guardar**, **Revisar** y **Descartar**. La compra también queda en **Por revisar**.
4. Después de guardar se puede **deshacer**.

«Guardar» solo aparece si no falta decidir nada. Sin tarjeta clara, en otra moneda o si ya hay una compra igual ese día, primero se revisa.

Si el cargo es de una suscripción registrada y llegó más caro, el aviso lo dice y ofrece **Guardar y actualizar** el precio.

Se reconocen MXN, USD, EUR, CAD, GBP, COP, JPY y BRL, con su clave, su símbolo o su nombre. En otra moneda se conserva el importe original y se proponen los pesos con el tipo de cambio de la última compra en esa moneda; si no hay ninguna, se escriben a mano.

## Comercios aprendidos

Al revisar una compra y cambiar su nombre o categoría, se puede pedir que Solance lo recuerde. Los siguientes avisos de ese comercio llegan ya corregidos. Se ven y se borran en **Ajustes → Comercios aprendidos**, y viajan en el respaldo.

## Avisos repetidos

| Situación | Resultado |
|---|---|
| Banco y cartera avisan del mismo importe con menos de 10 minutos de diferencia y sin terminaciones distintas | Una compra |
| La cartera muestra otra terminación (número virtual), con el mismo comercio y menos de 3 minutos, avise antes o después que el banco | Una compra |
| Mismo importe en dos comercios reconocidos y distintos | Dos compras |
| La misma app actualiza su aviso | Una compra |
| La misma app manda dos avisos iguales | Dos compras |
| Llega el aviso de una suscripción que ya se registró sola | Una compra |

## Qué se lee

- **Apps bancarias** del catálogo `BankApps` o cuyo nombre las identifique.
- **Google Wallet y Samsung Wallet.**
- **SMS**, solo si el remitente es un banco, o si el texto nombra a uno y trae la terminación de la tarjeta.
- **DiDi, Liverpool y Sears** también son tiendas: su aviso cuenta solo si nombra la tarjeta.
- **Mercado Pago** también tiene saldo propio: su aviso cuenta solo si nombra una tarjeta o el crédito.
- De cualquier otra app no se abre el contenido.

Se ignoran rechazos, abonos, devoluciones, promociones y compras con débito.

## Dónde está en el código

| Archivo | Función |
|---|---|
| `service/BankNotificationListener.kt` | Recibe los avisos de Android |
| `utils/NoticeReader.kt`, `utils/BankPurchaseParser.kt` | Del texto a la compra |
| `utils/MerchantCatalog.kt` | Nombre, categoría y logotipo del comercio |
| `utils/PurchaseMatcher.kt` | Decide si dos avisos son la misma compra |
| `data/repository/PlanningRepository.kt` | Guarda, descarta y deshace |
| `notification/PurchaseNotifier.kt` | Dibuja la notificación |

Para agregar un banco, incluye su paquete en `knownBankPackages` o su marca en `brandPatterns` (`data/model/BankApps.kt`), y un aviso de ejemplo en `PurchaseDetectionTest`.

## Límites

Hay pruebas con avisos reales de Openbank, BBVA, Nu, Amex y Google Wallet. Los demás bancos se prueban con textos sintéticos: su formato real puede variar. Si uno no se reconoce, pégalo en «Probar con un texto». Si Android detiene el servicio, quita a Solance de la optimización de batería.
