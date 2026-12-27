# 💳 Solance - App de Finanzas Mexicana

Versión actual: **2.9.0 (62)** · Android 9 o posterior.

Esta versión conserva el diseño avanzado de Solance, la conciliación de pagos generales y específicos, los cálculos MSI y la base local cifrada con SQLCipher. La 2.1 agrega suscripciones, presupuestos, meses anteriores e historial de pagos, y une los avisos repetidos de una misma compra. La 2.3 agrega la proyección de los próximos meses con simulador a meses, la recomendación de tarjeta, devoluciones y bonificaciones, anualidades, etiquetas, compras en otra divisa, conciliación del estado de cuenta, respaldo automático, resúmenes en PDF y CSV, un widget y botones de ajustes rápidos. La navegación es Inicio, Movimientos, Análisis y Ajustes, con un «+» central para agregar; los cambios están en [CHANGELOG.md](./CHANGELOG.md). Los meses usan la zona horaria del dispositivo y los importes se calculan en centavos.

Desde la 2.5 toda la app usa pantallas de un solo color, mosaicos y cifras grandes. En Inicio cada tarjeta es una placa de su color; la que toca pagar primero va desplegada. Muestra hasta tres compras pendientes en filas sueltas. Cada compra identifica su tarjeta por nombre, color y últimos dígitos. «Ver todos» abre una pantalla independiente con filtros por tarjeta y acceso al detalle.

Desde la 2.6 una compra puede ser de varias personas, por porcentaje, y una tarjeta puede tener adicionales. En la tarjeta sigue siendo una sola compra; la app lleva la cuenta de lo que debe cada quien, también a meses. Cualquier compra puede tener un recordatorio, para uno mismo o para recordárselo a quien debe su parte.

Desde la 2.9 cada tarjeta puede dar cashback, millas o puntos, por dólar o por pesos, y la app calcula lo ganado. Si una tarjeta da por dólar, consulta el tipo de cambio de referencia en api.frankfurter.dev; es lo único que busca en internet y no envía datos de las compras.

El panorama financiero incluye deuda y crédito disponible, consumo acumulado diario, compras frente a pagos con ventanas de 3/6/12 meses, distribución por categorías, estadísticas de compra y fechas de pago por tarjeta. Compara el mes en curso con el mismo tramo del anterior. Respeta la barra de estado y el recorte de cámara.

La detección (ver [BANK_NOTIFICATIONS_FEATURE.md](./BANK_NOTIFICATIONS_FEATURE.md)) reconoce las marcas bancarias del catálogo, Google Wallet, SMS bancarios, notificaciones extendidas y líneas de compras separadas; distingue importes de saldos y evita seleccionar tarjetas ambiguas. En Ajustes se puede probar localmente el texto de una notificación. Las pruebas del detector usan formatos sintéticos, no representan compatibilidad certificada con cada versión de las apps bancarias. Los pagos personalizados mantienen el importe elegido mientras se guardan.

Los respaldos nuevos se cifran con contraseña; se mantiene la importación de JSON heredado. Para desarrollo, usa JDK 17 y Android SDK 36:

~~~sh
./gradlew :app:testDebugUnitTest :app:assembleDebug

# APK para probar en un teléfono, a velocidad real
./gradlew :app:assemblePrueba
~~~

Para generar una versión de distribución necesitas tu propia configuración local de firma, siguiendo keystore.properties.example. Las claves, contraseñas, respaldos personales y binarios de distribución no se incluyen en este repositorio.

Validación de 2.9.0: 459 pruebas en la JVM aprobadas, incluidas las que dibujan cada pantalla y recorren la app completa. El widget, los avisos y el PDF se dibujan en esas pruebas, pero la hora a la que llegan los recordatorios en un teléfono en reposo, el widget en un lanzador real, los ajustes rápidos y la carpeta del respaldo automático no se han probado en un teléfono. Las pruebas Android de `androidTest` compilan, pero no se han ejecutado en un dispositivo para esta versión; la última validación en dispositivo fue la de 1.6.0.


Una aplicación moderna y minimalista para gestionar tus tarjetas de crédito mexicanas, diseñada con Material Design 3 y Jetpack Compose.

## ✨ Características

- 📱 **Interfaz moderna y minimalista** - Diseño inspirado en Material Design 3 de Google
- 💳 **Gestión de tarjetas** - Agrega, edita y visualiza tus tarjetas de crédito
- 🏦 **Bancos mexicanos** - Soporta los principales bancos de México (BBVA, Banamex, Santander, etc.)
- 💰 **Seguimiento de gastos** - Registra y categoriza tus compras
- 📊 **Visualización clara** - Ve el resumen de tus gastos y crédito disponible
- 🎨 **Animaciones fluidas** - Transiciones suaves y experiencia de usuario agradable
- 🌈 **Colores personalizados** - Cada banco y tipo de tarjeta tiene su color característico

## 🏗️ Arquitectura

La aplicación está construida siguiendo las mejores prácticas de Android:

- **MVVM** - Arquitectura Model-View-ViewModel
- **Room Database** - Almacenamiento local persistente
- **Jetpack Compose** - UI declarativa moderna
- **Kotlin Coroutines & Flow** - Programación asíncrona reactiva
- **Navigation Component** - Navegación type-safe
- **Material Design 3** - Sistema de diseño moderno

## 📦 Estructura del Proyecto

```
app/src/main/java/com/example/solanceapp/
├── data/
│   ├── dao/                    # Data Access Objects
│   ├── database/               # Room Database
│   ├── model/                  # Entidades y modelos
│   └── repository/             # Repositorios
├── navigation/                 # Configuración de navegación
├── ui/
│   ├── components/             # Componentes reutilizables
│   ├── screens/                # Pantallas de la app
│   └── theme/                  # Tema y colores
├── viewmodel/                  # ViewModels
└── MainActivity.kt             # Activity principal
```

## 🎨 Características de Diseño

- **Paleta**: `ui/theme/Color.kt` define los tonos de los modos claro y oscuro y las seis parejas de colores (`SolBrands`). En pantalla se usan siempre desde `SolanceDesign`. `CardColors.kt` da a cada tarjeta un tono propio y el texto que se lee encima; `BrandTest` comprueba el contraste de todas las combinaciones.
- **Tipografía**: Big Shoulders para montos y títulos (licencia OFL en `assets/licenses`) y Geist para lo demás.
- **Movimiento**: `ui/theme/Motion.kt` reúne duraciones, entradas escalonadas e inclinación con el sensor.
- **Componentes**: `ui/components/`, con `CreditCardView`, `Slab` (placas, pantallas vacías y botón deslizable), `Sun`, `Celebration`, `Charts`, `FormComponents`, `Sheets`, `Dialogs` y `SolanceComponents`.

## 🚀 Funcionalidades

### 1. Gestión de Tarjetas
- Agregar nueva tarjeta con:
  - Nombre personalizado
  - Tipo (Visa, Mastercard, American Express)
  - Banco emisor
  - Límite de crédito
  - Día de corte y pago
- Editar información de tarjetas existentes
- Eliminar tarjetas

### 2. Seguimiento de Transacciones
- Registrar compras con:
  - Descripción
  - Monto
  - Categoría, sugerida según el comercio
  - Notas opcionales
- Ver historial de transacciones
- Eliminar transacciones

### 3. Visualización
- Resumen general de todas las tarjetas
- Gasto total vs límite de crédito
- Porcentaje de uso por tarjeta
- Crédito disponible

## 🛠️ Tecnologías Utilizadas

- **Kotlin** - Lenguaje de programación
- **Jetpack Compose** - UI toolkit moderno
- **Room** - Persistencia de datos
- **Navigation Compose** - Navegación
- **Kotlin Coroutines** - Concurrencia
- **Flow** - Streams reactivos
- **Material Design 3** - Sistema de diseño
- **ViewModel** - Gestión de estado

## 📱 Pantallas

1. **Inicio** - Saldo total, tarjetas, próximos pagos y gastos activos
2. **Movimientos** - Compras y pagos de todas las tarjetas, con búsqueda y filtros
3. **Análisis** - Ritmo de gasto, categorías, compras frente a pagos y fechas de pago
4. **Detalle de Tarjeta** - Corte, crédito, ciclo abierto y compras
5. **Detalle de Compra** - Saldo, meses sin intereses y pagos
6. **Compra, pago y tarjeta** - Formularios para registrar y editar
7. **Por revisar, Suscripciones y Presupuestos** - Compras detectadas, cargos que se repiten y topes por categoría
8. **Próximos meses, Estado de cuenta y Comercios aprendidos** - Proyección con simulador, conciliación de un corte y nombres recordados
9. **Ajustes** - Tema, recordatorios, seguridad, detección y respaldo

## 🔒 Seguridad

### Configuración de Release
Este proyecto implementa las mejores prácticas de seguridad para Android:

- **Credenciales protegidas**: Las contraseñas del keystore NO están en el código
- **ProGuard/R8**: Ofuscación y optimización activadas para builds de release
- **Base de datos cifrada**: SQLCipher, con la clave protegida por Android Keystore
- **Bloqueo de la app**: Huella, rostro o el PIN del teléfono al abrir

### ⚠️ IMPORTANTE: Primera Configuración

Antes de hacer un build de release:

1. Lee la guía completa: **[SECURITY_SETUP.md](./SECURITY_SETUP.md)**
2. Mueve tu keystore fuera del repositorio
3. Crea el archivo `keystore.properties` (ver `keystore.properties.example`)
4. **NUNCA** versiones archivos `.keystore` o `keystore.properties`

```bash
# Configuración rápida
cp keystore.properties.example keystore.properties
# Edita keystore.properties con tus credenciales reales
```

## 🎯 Próximas Mejoras

- [x] ProGuard y seguridad de código
- [x] Configuración segura de keystore
- [x] Notificaciones de fechas de pago
- [x] Estadísticas y gráficas
- [x] Exportar datos a CSV
- [ ] Backup en la nube
- [x] Widget de home screen
- [x] Modo oscuro
- [x] Importe original de compras en otra divisa

## 📄 Licencia

Este proyecto es de código abierto y está disponible bajo la licencia MIT.

## 👨‍💻 Autor

Desarrollado con ❤️ para la comunidad mexicana de finanzas personales.
