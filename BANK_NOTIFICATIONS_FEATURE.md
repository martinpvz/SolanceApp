# 🏦 Feature: Detección Automática de Compras Bancarias

## 📋 Descripción

Esta nueva característica permite a SolanceApp detectar automáticamente compras realizadas con tus tarjetas de crédito leyendo las notificaciones de tu banco. Cuando se detecta una compra, la app te muestra una notificación con la opción de agregar la transacción automáticamente.

## ✨ Características

- 🔍 **Detección automática** de compras desde notificaciones bancarias
- 💳 **Soporta múltiples bancos** (BBVA y American Express por ahora)
- 📱 **Notificación inteligente** con opción de agregar o ignorar
- 🎯 **Autocompletado** de monto, descripción y tarjeta
- 🔒 **100% local** - No envía datos a ningún servidor

## 🏦 Bancos Soportados

### BBVA México
- ✅ Compras en comercios
- ✅ Compras en línea
- ✅ Extracción de monto, comercio y últimos 4 dígitos

### American Express México
- ✅ Compras nacionales e internacionales
- ✅ Extracción de monto y comercio
- ✅ Identificación automática de tarjeta

## 🚀 Cómo Activar

### Paso 1: Dar permiso de acceso a notificaciones

1. Abre **Configuración** en tu celular
2. Ve a **Apps** o **Aplicaciones**
3. Busca y selecciona **Solance App**
4. Toca en **Permisos** o **Permisos de app**
5. Busca **Acceso a notificaciones** o **Notification Access**
6. Activa el permiso para Solance App

### Paso 2: Activar la característica en la app

1. Abre **Solance App**
2. Ve a **Configuración** (⚙️)
3. Busca la opción **"Detección automática de compras"**
4. Activa el interruptor
5. ¡Listo! La app empezará a detectar compras

## 💡 Cómo Funciona

1. **Recibes una notificación** de tu banco sobre una compra
2. **SolanceApp detecta** automáticamente la información (monto, comercio, tarjeta)
3. **Te muestra una notificación** con los detalles detectados
4. **Dos opciones:**
   - ✅ **"Agregar"** - Se abre la pantalla con los datos pre-llenados
   - ❌ **"Ignorar"** - Descarta la notificación

## 📊 Ejemplo de Uso

### Escenario Real:

1. Compras $450.00 en OXXO con tu tarjeta BBVA
2. BBVA envía notificación: "Compra aprobada - $450.00 en OXXO GAS *1234"
3. SolanceApp detecta y te notifica: "💡 Nueva compra detectada - $450.00 en OXXO GAS"
4. Tocas "Agregar"
5. La pantalla se abre con:
   - Monto: `450.00` ✅
   - Descripción: `OXXO GAS` ✅
   - Tarjeta: Autoseleccionada si tienes una *1234 ✅
6. Solo ajustas la categoría y guardas

## 🔒 Privacidad y Seguridad

- ✅ **Todo es local** - No se envía información a internet
- ✅ **Solo lee notificaciones** de bancos soportados
- ✅ **No almacena** números de tarjeta completos
- ✅ **Puedes desactivar** en cualquier momento
- ✅ **Código abierto** - Puedes revisar cómo funciona

## ⚙️ Configuración Técnica

### Permisos Requeridos

```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" />
```

### Servicio

```kotlin
// BankNotificationListener.kt
class BankNotificationListener : NotificationListenerService() {
    // Escucha notificaciones de apps bancarias
    // Parsea información de compras
    // Crea notificaciones de Solance
}
```

### Bancos Soportados (Código)

```kotlin
enum class SupportedBank(
    val displayName: String,
    val packageNames: List<String>
) {
    BBVA(
        displayName = "BBVA",
        packageNames = listOf(
            "com.bancomer.mbanking",
            "com.bbva.bbvacontigo",
            "com.bbva.nxt_mexico"
        )
    ),
    AMEX(
        displayName = "American Express",
        packageNames = listOf(
            "com.americanexpress.android.acctsvcs.us",
            "com.amexmexico.android"
        )
    )
}
```

## 🛠️ Agregar Más Bancos

Para agregar soporte a otro banco:

1. **Identifica el package name** de la app del banco
2. **Analiza el formato** de sus notificaciones
3. **Agrega al enum** `SupportedBank`:
   ```kotlin
   BANCO_NUEVO(
       displayName = "Banco Nuevo",
       packageNames = listOf("com.banconuevo.app")
   )
   ```
4. **Crea función de parseo**:
   ```kotlin
   private fun parseBancoNuevoNotification(...): DetectedTransaction? {
       // Tu lógica aquí
   }
   ```

## 🐛 Troubleshooting

### La app no detecta compras

1. ✅ Verifica que diste permiso de acceso a notificaciones
2. ✅ Asegúrate que la característica esté activada en Configuración
3. ✅ Confirma que tu banco está en la lista de soportados
4. ✅ Revisa que las notificaciones de tu banco estén activas

### Detecta mal la información

- Los parsers están optimizados para los formatos más comunes
- Algunos bancos usan formatos diferentes según el tipo de compra
- Puedes ajustar manualmente después de agregar

### El servicio se detiene

- Android puede detener servicios en segundo plano para ahorrar batería
- Agrega Solance a las excepciones de optimización de batería:
  - Configuración → Batería → Optimización de batería
  - Busca Solance y selecciona "No optimizar"

## 🔮 Próximas Mejoras

- [ ] Soporte para más bancos (Santander, Banamex, Nu, etc.)
- [ ] Detección de pagos y abonos
- [ ] Estadísticas de detecciones
- [ ] Configuración por banco
- [ ] Machine learning para mejorar precisión

## 📝 Notas de Versión

### Versión 1.5 (Actual)
- ✅ Soporte inicial: BBVA y AMEX
- ✅ Detección de compras
- ✅ Notificaciones con acciones
- ✅ Autocompletado de transacciones
- ✅ Configuración on/off

### Próxima versión (1.6)
- 🔜 Más bancos
- 🔜 Mejor UI de configuración
- 🔜 Logs de detecciones

## 💬 Feedback

Si encuentras problemas o tienes sugerencias:
- El parser puede no funcionar con todos los formatos de notificación
- Reporta ejemplos de notificaciones que no se detecten correctamente
- Sugiere bancos que quieras agregar

---

**Desarrollado con ❤️ para la comunidad mexicana**
