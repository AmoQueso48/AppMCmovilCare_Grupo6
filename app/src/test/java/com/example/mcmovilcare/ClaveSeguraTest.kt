package com.example.mcmovilcare

import android.util.Base64
import com.example.mcmovilcare.utils.ClaveSegura
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic

class ClaveSeguraTest : StringSpec({

    beforeTest {
        mockkStatic(Base64::class)
        every { Base64.encodeToString(any(), any()) } answers {
            java.util.Base64.getEncoder().encodeToString(firstArg<ByteArray>())
        }
        every { Base64.decode(any<String>(), any()) } answers {
            java.util.Base64.getDecoder().decode(firstArg<String>())
        }
    }

    afterTest {
        unmockkStatic(Base64::class)
    }

    "crear() debe generar un hash con formato sal:derivada y distinto cada vez por la sal aleatoria" {
        val hash1 = ClaveSegura.crear("MiClave123!")
        val hash2 = ClaveSegura.crear("MiClave123!")

        hash1 shouldContain ":"
        hash1.split(":").size shouldBe 2
        hash1 shouldNotBe hash2
    }

    "verificar() debe retornar true con la clave correcta y false con una clave incorrecta" {
        val almacenada = ClaveSegura.crear("Secreto2026")

        ClaveSegura.verificar("Secreto2026", almacenada) shouldBe true
        ClaveSegura.verificar("ClaveEquivocada", almacenada) shouldBe false
        ClaveSegura.verificar("", almacenada) shouldBe false
    }

    "verificar() debe retornar false ante formatos inválidos o Base64 corrupto sin lanzar excepción" {
        ClaveSegura.verificar("abc", "").shouldBe(false)
        ClaveSegura.verificar("abc", "sin_separador").shouldBe(false)
        ClaveSegura.verificar("abc", "parte1:parte2:parte3").shouldBe(false)
        ClaveSegura.verificar("abc", "no_es_base64_valido!!!:tampoco%%%").shouldBe(false)
    }
})