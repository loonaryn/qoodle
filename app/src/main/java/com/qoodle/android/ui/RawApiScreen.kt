package com.qoodle.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch

/** moodle.py `raw <wsfunction> [k=v ...]`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RawApiScreen(vm: MoodleViewModel, nav: NavController) {
    var fn by remember { mutableStateOf("core_webservice_get_site_info") }
    var params by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), title = { Text("Raw API") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
            OutlinedTextField(value = fn, onValueChange = { fn = it }, label = { Text("wsfunction") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = params, onValueChange = { params = it }, label = { Text("параметры k=v (по одному в строке или через пробел)") }, modifier = Modifier.fillMaxWidth().height(100.dp))
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                scope.launch {
                    loading = true; error = null
                    try {
                        val plist = params.split("\n", " ", ",").filter { it.contains("=") }.map { val i = it.indexOf('='); it.substring(0, i).trim() to it.substring(i + 1).trim() }
                        val out = vm.api.call(fn.trim(), plist)
                        output = when (out) {
                            is org.json.JSONObject -> out.toString(1)
                            is org.json.JSONArray -> out.toString(1)
                            else -> out.toString()
                        }.take(8000)
                    } catch (e: Exception) { error = e.message }
                    loading = false
                }
            }, enabled = !loading && fn.isNotBlank(), modifier = Modifier.fillMaxWidth()) { if (loading) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Вызвать") }
            error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f)) {
                item { SelectionContainer { Text(output, style = MaterialTheme.typography.bodySmall) } }
            }
        }
    }
}
