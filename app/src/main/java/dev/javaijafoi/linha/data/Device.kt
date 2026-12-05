package dev.javaijafoi.linha.data

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import java.util.Locale

/** Marca do aparelho, para os textos de ajuda falarem o caminho certo (Xiaomi x Motorola x outros). */
enum class DeviceFamily { XIAOMI, MOTOROLA, SAMSUNG, OUTRO }

fun deviceFamily(): DeviceFamily {
    val b = (Build.MANUFACTURER + " " + Build.BRAND).lowercase(Locale.ROOT)
    return when {
        b.contains("xiaomi") || b.contains("redmi") || b.contains("poco") -> DeviceFamily.XIAOMI
        b.contains("motorola") || b.contains("moto") || b.contains("lenovo") -> DeviceFamily.MOTOROLA
        b.contains("samsung") -> DeviceFamily.SAMSUNG
        else -> DeviceFamily.OUTRO
    }
}

/** Caminho para "Permitir configurações restritas", do jeito que aparece em cada marca. */
fun restrictedSettingsHint(): String = when (deviceFamily()) {
    DeviceFamily.XIAOMI ->
        "No Poco/Xiaomi (HyperOS): 1) toque em “Ativar notificações” e tente ligar o Linha uma vez, para o aviso aparecer; 2) toque em “Abrir Info do App”, role até o fim da tela (ou menu ⋮) e toque em “Permitir configurações restritas”; 3) volte e ligue a chave."
    DeviceFamily.SAMSUNG ->
        "Se aparecer “Configuração restrita”: toque em OK, depois em “Abrir Info do App”, toque no menu ⋮ (canto de cima) > “Permitir configurações restritas” e confirme com PIN ou digital. Volte e ligue a chave do Linha."
    else ->
        "Se o Android mostrar “Configuração restrita” (normal em app instalado por APK): toque em OK, depois em “Abrir Info do App”, toque no menu ⋮ no canto de cima > “Permitir configurações restritas” e confirme com PIN ou digital. Volte e ligue a chave do Linha."
}

/** O Linha é a tela inicial padrão agora? */
fun isDefaultLauncher(context: Context): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return rm.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager.resolveActivity(home, 0)?.activityInfo?.packageName == context.packageName
    } catch (_: Throwable) {
        false
    }
}

/**
 * Abre a tela do sistema onde se escolhe o app de início. Serve para trocar de volta
 * para o launcher anterior. Tenta a tela própria, depois "Apps padrão", depois Configurações.
 */
fun openHomeChooserSettings(context: Context): Boolean {
    val candidates = listOf(
        Intent(Settings.ACTION_HOME_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) == null) continue
            context.startActivity(intent)
            return true
        } catch (_: Throwable) {
        }
    }
    return false
}
