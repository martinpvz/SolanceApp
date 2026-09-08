# 💳 Solance - App de Finanzas Mexicana

Versión actual: **1.7.0 (38)** · Android 9 o posterior.

Esta versión conserva el diseño avanzado de Solance, la conciliación de pagos generales y específicos, los cálculos MSI y la base local cifrada con SQLCipher. Incluye gastos activos en inicio y gráficas de consumo mensual y por categoría desde el saldo total o «Análisis». Los meses usan la zona horaria del dispositivo y los importes se calculan en centavos.

El inicio muestra hasta tres compras pendientes en una sola lista de filas de altura uniforme. Cada compra identifica su tarjeta por nombre, color y últimos dígitos. «Ver todos» abre una pantalla independiente con filtros por tarjeta y acceso al detalle.

El panorama financiero incluye deuda y crédito disponible, consumo acumulado diario, compras frente a pagos con ventanas de 3/6/12 meses, distribución por categorías, estadísticas de compra y fechas de pago por tarjeta. Compara el mes en curso con el mismo tramo del anterior. Respeta la barra de estado y el recorte de cámara.

La detección reconoce las marcas bancarias del catálogo, notificaciones extendidas y líneas de compras separadas; distingue importes de saldos y evita seleccionar tarjetas ambiguas. En Ajustes se puede probar localmente el texto de una notificación. Las pruebas del detector usan formatos sintéticos, no representan compatibilidad certificada con cada versión de las apps bancarias. Los pagos personalizados mantienen el importe elegido mientras se guardan.

Los respaldos nuevos se cifran con contraseña; se mantiene la importación de JSON heredado. Para desarrollo, usa JDK 17 y Android SDK 36:

~~~sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
~~~

Para generar una versión de distribución necesitas tu propia configuración local de firma, siguiendo keystore.properties.example. Las claves, contraseñas, respaldos personales y binarios de distribución no se incluyen en este repositorio.

Validación de 1.6.0: 74 pruebas unitarias y 4 pruebas Android aprobadas, incluida la migración de datos sin cifrar a SQLCipher.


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

### Paleta de Colores
- **Primary**: Azul moderno (#1E88E5)
- **Secondary**: Verde azulado (#26A69A)
- **Background**: Gris claro (#F5F7FA)
- **Colores de estado**: Success, Warning, Error, Info

### Componentes Personalizados
- `CreditCardView` - Tarjeta de crédito con gradiente
- `TransactionItem` - Item de transacción con iconos por categoría
- `SolanceTextField` - Campo de texto personalizado
- `SolanceDropdown` - Selector dropdown
- `SolancePrimaryButton` - Botón principal con loading state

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
  - Categoría (12 categorías predefinidas)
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

1. **Home** - Lista de tarjetas con resumen general
2. **Detalle de Tarjeta** - Información y transacciones de una tarjeta
3. **Agregar/Editar Tarjeta** - Formulario para gestionar tarjetas
4. **Agregar Transacción** - Registrar nueva compra

## 🔒 Seguridad

### Configuración de Release
Este proyecto implementa las mejores prácticas de seguridad para Android:

- **Credenciales protegidas**: Las contraseñas del keystore NO están en el código
- **ProGuard/R8**: Ofuscación y optimización activadas para builds de release
- **Base de datos encriptable**: Infraestructura lista para activar encriptación
- **Autenticación biométrica**: Protección adicional para acceso a la app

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
- [ ] Notificaciones de fechas de pago
- [ ] Estadísticas y gráficas
- [ ] Exportar datos a CSV
- [ ] Backup en la nube
- [ ] Widget de home screen
- [x] Modo oscuro
- [ ] Soporte para múltiples monedas

## 📄 Licencia

Este proyecto es de código abierto y está disponible bajo la licencia MIT.

## 👨‍💻 Autor

Desarrollado con ❤️ para la comunidad mexicana de finanzas personales.
