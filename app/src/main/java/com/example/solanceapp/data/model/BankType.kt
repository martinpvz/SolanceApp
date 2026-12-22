package com.example.solanceapp.data.model

enum class BankType {
    BBVA,
    BANAMEX,
    SANTANDER,
    BANORTE,
    HSBC,
    SCOTIABANK,
    INBURSA,
    BANCO_AZTECA,
    BANREGIO,
    AFIRME,
    INVEX,
    NU,
    HEY_BANCO,
    KLAR,
    AMERICAN_EXPRESS,
    DIDI,
    MIFEL,
    OPENBANK,
    LIVERPOOL,
    SEARS,
    STORI,
    PLATA,
    RAPPICARD,
    MERCADO_PAGO,
    UALA,
    OTRO;

    fun getDisplayName(): String {
        return when (this) {
            BBVA -> "BBVA México"
            BANAMEX -> "Citibanamex"
            SANTANDER -> "Santander"
            BANORTE -> "Banorte"
            HSBC -> "HSBC"
            SCOTIABANK -> "Scotiabank"
            INBURSA -> "Inbursa"
            BANCO_AZTECA -> "Banco Azteca"
            BANREGIO -> "Banregio"
            AFIRME -> "Afirme"
            INVEX -> "Invex"
            NU -> "Nu"
            HEY_BANCO -> "Hey Banco"
            KLAR -> "Klar"
            AMERICAN_EXPRESS -> "American Express"
            DIDI -> "DiDi Card"
            MIFEL -> "Mifel"
            OPENBANK -> "Openbank"
            LIVERPOOL -> "Liverpool"
            SEARS -> "Sears"
            STORI -> "Stori"
            PLATA -> "Plata"
            RAPPICARD -> "RappiCard"
            MERCADO_PAGO -> "Mercado Pago"
            UALA -> "Ualá"
            OTRO -> "Otro"
        }
    }

    fun getBankColor(): Long {
        return when (this) {
            BBVA -> 0xFF004481
            BANAMEX -> 0xFFDA291C
            SANTANDER -> 0xFFEC0000
            BANORTE -> 0xFFED1C24
            HSBC -> 0xFFDB0011
            SCOTIABANK -> 0xFFED1C24
            INBURSA -> 0xFF003DA5
            BANCO_AZTECA -> 0xFF00A94F
            BANREGIO -> 0xFF0033A0
            AFIRME -> 0xFF00A650
            INVEX -> 0xFF003087
            NU -> 0xFF820AD1
            HEY_BANCO -> 0xFFFF6B00
            KLAR -> 0xFF00D632
            AMERICAN_EXPRESS -> 0xFF006FCF
            DIDI -> 0xFFFF6B35
            MIFEL -> 0xFF005EB8
            OPENBANK -> 0xFF00A651
            LIVERPOOL -> 0xFFE41937
            SEARS -> 0xFF006FB9
            STORI -> 0xFF6C5DD3
            PLATA -> 0xFF2B2B2B
            RAPPICARD -> 0xFFFF441F
            MERCADO_PAGO -> 0xFF00A1EA
            UALA -> 0xFF3A56F5
            OTRO -> 0xFF607D8B
        }
    }
}
