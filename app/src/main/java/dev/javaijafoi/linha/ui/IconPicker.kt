package dev.javaijafoi.linha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.LinhaApp
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.IconPackInfo
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.normalizeSearchText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Segurar o app > Trocar ícone. Abas: Básico (original, uma cor, letra), Desenhos (galeria do Linha)
 * e uma aba por pacote de ícones instalado. [onPick] recebe o valor salvo, ou null para seguir os Ajustes.
 */
@Composable
fun IconPickerDialog(
    app: AppEntry,
    settings: LauncherSettings,
    pal: Pal,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current.applicationContext as LinhaApp
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { ctx.iconPacks.installedPacks() }
    }
    val current = settings.iconOverrides[app.packageName]
    // Abre direto em Desenhos quando o app caiu na letra (ex.: Câmera sem versão de uma cor).
    var tab by remember { mutableStateOf(if (current?.startsWith("p:") == true) 2 else if (current?.startsWith("g:") == true || app.mono == null) 1 else 0) }
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1B1E),
        titleContentColor = pal.ink,
        textContentColor = pal.muted,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, pal, 36.dp, RoundedCornerShape(10.dp))
                Spacer(Modifier.width(12.dp))
                Text("Ícone · ${app.label}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column {
                val tabs = listOf("Básico", "Desenhos") + packs.map { it.label }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    tabs.forEachIndexed { i, t ->
                        val on = i == tab
                        Text(
                            t,
                            color = if (on) Color.Black else pal.muted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (on) pal.ink else Color(0xFF26272A))
                                .clickable { tab = i; query = "" }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                if (packs.isEmpty() && tab == 1) {
                    Text(
                        "Dica: instale um pacote de ícones (ex.: Arcticons, Lawnicons) e ele aparece aqui como outra aba.",
                        color = pal.dim, fontSize = 11.5.sp, modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                // Altura fixa: o diálogo não pula ao trocar de aba.
                Column(Modifier.height(380.dp)) {
                when (tab) {
                    0 -> BasicChoices(app, settings, pal, current, onPick)
                    1 -> {
                        SearchField(query, pal) { query = it }
                        val list = remember(query) { searchGlyphs(query) }
                        val guess = remember(app.label) { guessGlyph(app.label) }
                        val ordered = if (query.isBlank() && guess != null) listOf(guess) + (list - guess) else list
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        ) {
                            items(ordered, key = { it.key }) { gl ->
                                Cell(selected = current == "g:${gl.key}", pal = pal, onClick = { onPick("g:${gl.key}") }) {
                                    // Leitor de tela fala o nome do desenho, não o do app.
                                    Box(Modifier.clearAndSetSemantics { contentDescription = gl.name }) {
                                        AppIcon(app, pal, 40.dp, force = "g:${gl.key}")
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val pack = packs.getOrNull(tab - 2)
                        if (pack != null) PackGrid(app, pack, pal, current, query, { query = it }, onPick)
                    }
                }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = pal.muted) }
        }
    )
}

@Composable
private fun BasicChoices(app: AppEntry, settings: LauncherSettings, pal: Pal, current: String?, onPick: (String?) -> Unit) {
    val options = listOf(
        null to "Seguir o estilo dos Ajustes",
        "original" to "Original",
        "mono" to "Monocromático",
        "letra" to "Letra inicial"
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { (opt, label) ->
            val selected = opt == current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) pal.accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onPick(opt) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                // Prévia de "seguir os Ajustes" ignora a escolha à mão atual.
                val preview = opt ?: when (settings.iconStyle) {
                    dev.javaijafoi.linha.data.IconStyle.ORIGINAL -> "original"
                    else -> "mono"
                }
                AppIcon(app, pal, 36.dp, RoundedCornerShape(10.dp), force = preview)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, color = if (selected) pal.accent else pal.ink, fontSize = 15.sp)
                    if (opt == "mono" && app.mono == null) {
                        Text("Este app não traz versão de uma cor; usa um desenho parecido", color = pal.dim, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PackGrid(
    app: AppEntry,
    pack: IconPackInfo,
    pal: Pal,
    current: String?,
    query: String,
    onQuery: (String) -> Unit,
    onPick: (String?) -> Unit
) {
    val repo = (LocalContext.current.applicationContext as LinhaApp).iconPacks
    val data by produceState<Pair<List<String>, String?>?>(null, pack.packageName) {
        value = withContext(Dispatchers.IO) {
            repo.drawables(pack.packageName) to repo.drawableFor(pack.packageName, app)
        }
    }
    val d = data
    if (d == null) {
        Text("Abrindo ${pack.label}…", color = pal.dim, fontSize = 13.sp)
        return
    }
    val (all, match) = d
    SearchField(query, pal, onQuery)
    // Sem busca: primeiro o desenho feito para este app, depois os de nome parecido, depois o resto.
    val list by produceState(listOfNotNull(match), query, all, match) {
        value = withContext(Dispatchers.Default) {
            val q = normalizeSearchText(query).replace(' ', '_')
            if (q.isNotEmpty()) {
                all.filter { it.contains(q) }
            } else {
                val words = normalizeSearchText(app.label).split(' ').filter { it.length >= 3 }
                val similar = all.filter { n -> words.any { n.contains(it) } }
                (listOfNotNull(match) + similar + all).distinct()
            }
        }
    }
    Text("${all.size} desenhos", color = pal.dim, fontSize = 11.5.sp, modifier = Modifier.padding(bottom = 6.dp))
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(290.dp)
    ) {
        items(list, key = { it }) { name ->
            val value = "p:${pack.packageName}|$name"
            Cell(selected = current == value, pal = pal, onClick = { onPick(value) }) {
                PackImage(pack.packageName, name, name, 40.dp)
            }
        }
    }
}

@Composable
private fun Cell(selected: Boolean, pal: Pal, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (selected) Modifier.border(2.dp, pal.accent, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick)
    ) { content() }
}

@Composable
private fun SearchField(query: String, pal: Pal, onChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF26272A))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (query.isEmpty()) Text("Buscar desenho (ex.: câmera)", color = pal.dim, fontSize = 14.sp)
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = pal.ink, fontSize = 14.sp),
            cursorBrush = SolidColor(pal.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
