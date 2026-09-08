#!/bin/bash

# ===================================================
# SCRIPT DE CONFIGURACIÓN DE SEGURIDAD - SOLANCEAPP
# ===================================================
# Este script te ayuda a configurar correctamente la seguridad
# del proyecto antes de hacer builds de producción.

set -e  # Salir en caso de error

echo "🔒 =========================================="
echo "   CONFIGURACIÓN DE SEGURIDAD - SolanceApp"
echo "=========================================="
echo ""

# Colores para output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# ===================================================
# PASO 1: Verificar archivos sensibles
# ===================================================
echo "📋 Paso 1: Verificando archivos sensibles..."

if [ -f "solance-release.keystore" ]; then
    echo -e "${RED}⚠️  ADVERTENCIA: Encontrado keystore en el repositorio!${NC}"
    echo ""
    echo "El archivo 'solance-release.keystore' NO debe estar en el proyecto."
    echo ""
    read -p "¿Deseas moverlo a un lugar seguro? (s/n): " move_keystore
    
    if [ "$move_keystore" = "s" ] || [ "$move_keystore" = "S" ]; then
        KEYSTORE_DIR="$HOME/keystores"
        mkdir -p "$KEYSTORE_DIR"
        mv solance-release.keystore "$KEYSTORE_DIR/"
        echo -e "${GREEN}✅ Keystore movido a: $KEYSTORE_DIR/solance-release.keystore${NC}"
        KEYSTORE_PATH="$KEYSTORE_DIR/solance-release.keystore"
    else
        echo -e "${YELLOW}⏭️  Saltando. Recuerda mover el keystore manualmente.${NC}"
        KEYSTORE_PATH="../solance-release.keystore"
    fi
else
    echo -e "${GREEN}✅ No se encontró keystore en el repositorio (correcto)${NC}"
    
    # Buscar en ubicación común
    if [ -f "$HOME/keystores/solance-release.keystore" ]; then
        KEYSTORE_PATH="$HOME/keystores/solance-release.keystore"
        echo -e "${GREEN}✅ Keystore encontrado en: $KEYSTORE_PATH${NC}"
    else
        echo -e "${YELLOW}⚠️  No se encontró keystore existente.${NC}"
        read -p "¿Deseas generar un nuevo keystore? (s/n): " generate_keystore
        
        if [ "$generate_keystore" = "s" ] || [ "$generate_keystore" = "S" ]; then
            KEYSTORE_DIR="$HOME/keystores"
            mkdir -p "$KEYSTORE_DIR"
            KEYSTORE_PATH="$KEYSTORE_DIR/solance-release.keystore"
            
            echo ""
            echo "Generando nuevo keystore..."
            echo "Por favor responde las siguientes preguntas:"
            echo ""
            
            keytool -genkey -v -keystore "$KEYSTORE_PATH" \
                -alias solance \
                -keyalg RSA \
                -keysize 2048 \
                -validity 10000
            
            echo -e "${GREEN}✅ Keystore generado exitosamente${NC}"
        else
            echo -e "${YELLOW}⏭️  Necesitarás configurar el keystore manualmente.${NC}"
            KEYSTORE_PATH="RUTA_A_TU_KEYSTORE"
        fi
    fi
fi

echo ""

# ===================================================
# PASO 2: Crear keystore.properties
# ===================================================
echo "📝 Paso 2: Configurando keystore.properties..."

if [ -f "keystore.properties" ]; then
    echo -e "${YELLOW}⚠️  El archivo keystore.properties ya existe.${NC}"
    read -p "¿Deseas sobrescribirlo? (s/n): " overwrite
    
    if [ "$overwrite" != "s" ] && [ "$overwrite" != "S" ]; then
        echo -e "${YELLOW}⏭️  Manteniendo archivo existente.${NC}"
        echo ""
        echo "=========================================="
        echo -e "${GREEN}✅ Configuración completada${NC}"
        echo "=========================================="
        exit 0
    fi
fi

# Pedir credenciales
echo ""
echo "Ingresa las credenciales del keystore:"
echo ""

read -p "Contraseña del keystore: " -s store_password
echo ""
read -p "Alias de la clave [solance]: " key_alias
key_alias=${key_alias:-solance}
read -p "Contraseña de la clave: " -s key_password
echo ""

# Crear keystore.properties
cat > keystore.properties << EOF
# ===================================================
# CONFIGURACIÓN DEL KEYSTORE - GENERADO AUTOMÁTICAMENTE
# ===================================================
# ⚠️ IMPORTANTE: Este archivo contiene credenciales sensibles
# NO lo subas al repositorio (está en .gitignore)

# Ruta al archivo keystore
storeFile=$KEYSTORE_PATH

# Contraseña del keystore
storePassword=$store_password

# Alias de la clave
keyAlias=$key_alias

# Contraseña de la clave
keyPassword=$key_password
EOF

chmod 600 keystore.properties  # Solo el propietario puede leer/escribir

echo -e "${GREEN}✅ Archivo keystore.properties creado${NC}"
echo ""

# ===================================================
# PASO 3: Verificar .gitignore
# ===================================================
echo "🔍 Paso 3: Verificando .gitignore..."

if grep -q "keystore.properties" .gitignore; then
    echo -e "${GREEN}✅ keystore.properties está en .gitignore${NC}"
else
    echo -e "${YELLOW}⚠️  Agregando keystore.properties a .gitignore${NC}"
    echo "keystore.properties" >> .gitignore
fi

if grep -q "*.keystore" .gitignore; then
    echo -e "${GREEN}✅ *.keystore está en .gitignore${NC}"
else
    echo -e "${YELLOW}⚠️  Agregando *.keystore a .gitignore${NC}"
    echo "*.keystore" >> .gitignore
fi

echo ""

# ===================================================
# PASO 4: Test de configuración
# ===================================================
echo "🧪 Paso 4: Probando configuración..."

if [ -f "$KEYSTORE_PATH" ]; then
    echo -e "${GREEN}✅ Keystore accesible${NC}"
else
    echo -e "${RED}❌ No se puede acceder al keystore en: $KEYSTORE_PATH${NC}"
fi

echo ""

# ===================================================
# PASO 5: Recomendaciones finales
# ===================================================
echo "=========================================="
echo -e "${GREEN}✅ CONFIGURACIÓN COMPLETADA${NC}"
echo "=========================================="
echo ""
echo "📋 PRÓXIMOS PASOS:"
echo ""
echo "1. Verifica que keystore.properties NO aparezca en Git:"
echo "   ${YELLOW}git status${NC}"
echo ""
echo "2. Haz un backup de tu keystore:"
echo "   ${YELLOW}cp $KEYSTORE_PATH ~/Backups/${NC}"
echo ""
echo "3. Prueba el build de release:"
echo "   ${YELLOW}./gradlew assembleRelease${NC}"
echo ""
echo "4. Lee la guía completa de seguridad:"
echo "   ${YELLOW}cat SECURITY_SETUP.md${NC}"
echo ""
echo "=========================================="
echo -e "${GREEN}¡Todo listo para builds seguros! 🚀${NC}"
echo "=========================================="
