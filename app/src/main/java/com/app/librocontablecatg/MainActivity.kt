package com.app.librocontablecatg

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.horizontalScroll
import androidx.core.content.edit
import com.app.librocontablecatg.ui.theme.LibroContableCATGTheme
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

enum class CategoriaGasto(val etiqueta: String) {
    ALIMENTACION("Alimentación"),
    TRANSPORTE("Transporte"),
    SERVICIOS("Servicios"),
    NEGOCIO("Negocio"),
    DEUDAS("Deudas"),
    OCIO("Ocio"),
    OTROS("Otros")
}


data class Gasto(
    val id: Int,
    val descripcion: String,
    val monto: Int,
    val categoria: CategoriaGasto = CategoriaGasto.OTROS,
    val esEntrada: Boolean = false // false = salida (-), true = entrada (+)
)

data class QuincenaCerrada(
    val numero: Int,
    val ingreso: Int,
    val gastado: Int,
    val ahorro: Int
)

data class CuentaBalance (
    val id: Int,
    val titulo: String,
    val montoTotal: Int,
    val montoRestante: Int,
    val esPasivo: Boolean // true = Deuda por pagar | false = Préstamo por cobrar
)

fun Int.formatearMoneda(): String {
    val formato = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CO"))
    return "$${formato.format(this)}"
}

class AlamacenamientoContable(context: Context) {
    private val prefs = context.getSharedPreferences("libro_contable_prefs", Context.MODE_PRIVATE)

    fun guardarTodo(
        numeroQuincena: Int,
        ingresoQuincena: Int,
        ingresoBloqueado: Boolean,
        ahorroAcumulado: Int,
        siguienteId: Int,
        gastos: List<Gasto>,
        historial: List<QuincenaCerrada>,
        cuentasBalance: List<CuentaBalance>
    ) {
        val jsonGastos = JSONArray()
        for(gasto in gastos) {
            val obj = JSONObject().apply {
                put("id", gasto.id)
                put("descripcion", gasto.descripcion)
                put("monto", gasto.monto)
                put("categoria", gasto.categoria.name)
                put("esEntrada", gasto.esEntrada)
            }
            jsonGastos.put(obj)
        }

        val jsonHistorial = JSONArray()
        for (item in historial) {
            val obj = JSONObject().apply {
                put("numero", item.numero)
                put("ingreso", item.ingreso)
                put("gastado", item.gastado)
                put("ahorro", item.ahorro)
            }
            jsonHistorial.put(obj)
        }

        val jsonCuentas = JSONArray()
        for (cuenta in cuentasBalance) {
            val obj = JSONObject().apply {
                put("id", cuenta.id)
                put("titulo", cuenta.titulo)
                put("montoTotal", cuenta.montoTotal)
                put("montoRestante", cuenta.montoRestante)
                put("esPasivo", cuenta.esPasivo)
            }
            jsonCuentas.put(obj)
        }

        prefs.edit {
            putInt("numero_quincena", numeroQuincena)
            putInt("ingreso_quincena", ingresoQuincena)
            putBoolean("ingreso_bloqueado", ingresoBloqueado)
            putInt("ahorro_acumulado", ahorroAcumulado)
            putInt("siguiente_id", siguienteId)
            putString("lista_gastos", jsonGastos.toString())
            putString("historial_quincenas", jsonHistorial.toString())
            putString("cuentas_balance", jsonCuentas.toString())
        }
    }

    fun cargarNumeroQuincena(): Int = prefs.getInt("numero_quincena", 1)
    fun cargarIngresoQuincena(): Int = prefs.getInt("ingreso_quincena", 0)
    fun cargarIngresoBloqueado(): Boolean = prefs.getBoolean("ingreso_bloqueado", false)
    fun cargarAhorroAcumulado(): Int = prefs.getInt("ahorro_acumulado", 0)
    fun cargarSiguienteId(): Int = prefs.getInt("siguiente_id", 1)

    fun cargarGastos(): List<Gasto> {
        val textoJson = prefs.getString("lista_gastos", null) ?: return emptyList()
        val jsonArray = JSONArray(textoJson)
        val resultado = mutableListOf<Gasto>()
        for(i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val nombreCat = obj.optString("categoria", CategoriaGasto.OTROS.name)
            val categoria = try {
                CategoriaGasto.valueOf(nombreCat)
            } catch (e: IllegalArgumentException) {
                CategoriaGasto.OTROS
            }
            resultado.add(
                Gasto(
                    id = obj.getInt("id"),
                    descripcion = obj.getString("descripcion"),
                    monto = obj.getInt("monto"),
                    categoria = categoria,
                    esEntrada = obj.optBoolean("esEntrada", false)
                )
            )
        }
        return resultado
    }

    fun cargarHistorial(): List<QuincenaCerrada> {
        val textoJson = prefs.getString("historial_quincenas", null) ?: return emptyList()
        val jsonArray = JSONArray(textoJson)
        val resultado = mutableListOf<QuincenaCerrada>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            resultado.add(
                QuincenaCerrada(
                    numero = obj.getInt("numero"),
                    ingreso = obj.getInt("ingreso"),
                    gastado = obj.getInt("gastado"),
                    ahorro = obj.getInt("ahorro")
                )
            )
        }
        return resultado
    }

    fun cargarCuentasBalance(): List<CuentaBalance> {
        val textoJson = prefs.getString("cuentas_balance", null) ?: return emptyList()
        val jsonArray = JSONArray(textoJson)
        val resultado = mutableListOf<CuentaBalance>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            resultado.add(
                CuentaBalance(
                    id = obj.getInt("id"),
                    titulo = obj.getString("titulo"),
                    montoTotal = obj.getInt("montoTotal"),
                    montoRestante = obj.getInt("montoRestante"),
                    esPasivo = obj.getBoolean("esPasivo")
                )
            )
        }
        return resultado
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LibroContableCATGTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PantallaLibroContableCATG(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun PantallaLibroContableCATG(modifier:Modifier = Modifier) {

    val context = LocalContext.current
    val almacenamiento = remember { AlamacenamientoContable(context) }

    // estados contanbles
    var numeroQuincena by remember { mutableIntStateOf(almacenamiento.cargarNumeroQuincena()) }
    var ingresoQuincena by remember { mutableIntStateOf(almacenamiento.cargarIngresoQuincena()) }
    var ingresoBloqueado by remember { mutableStateOf(almacenamiento.cargarIngresoBloqueado()) }
    var ahorroAcumulado by remember { mutableIntStateOf(almacenamiento.cargarAhorroAcumulado()) }
    var siguienteId by remember { mutableIntStateOf(almacenamiento.cargarSiguienteId()) }
    val listaGastos = remember { mutableStateListOf<Gasto>().apply { addAll(almacenamiento.cargarGastos()) } }
    val historialQuincenas = remember { mutableStateListOf<QuincenaCerrada>().apply { addAll(almacenamiento.cargarHistorial()) } }
    val cuentasBalance = remember { mutableStateListOf<CuentaBalance>().apply { addAll(almacenamiento.cargarCuentasBalance()) } }

    // Estado de los campos de texto
    var textoIngreso by remember { mutableStateOf(if (ingresoBloqueado && ingresoQuincena > 0) ingresoQuincena.toString() else "") }
    var errorLimiteIngreso by remember { mutableStateOf(false) }
    var mostrarDialogoCierre by remember { mutableStateOf(false) }
    var gastoAEditar by remember { mutableStateOf<Gasto?>(null) }
    var cuentaAAbonar by remember { mutableStateOf<CuentaBalance?>(null) }
    var textoMontoAbonado by remember { mutableStateOf("") }
    var textoEditarDescripcion by remember { mutableStateOf("") }
    var textoEditarMonto by remember { mutableStateOf("") }
    var categoriaAEditar by remember { mutableStateOf(CategoriaGasto.OTROS) }
    var textoDescripcion by remember { mutableStateOf("") }
    var textoMontoGasto by remember { mutableStateOf("") }
    var categoriaSeleccionada by remember { mutableStateOf(CategoriaGasto.ALIMENTACION) }
    var textoTituloCuenta by remember { mutableStateOf("") }
    var textoMontoCuenta by remember { mutableStateOf("") }
    var esPasivoSeleccionado by remember { mutableStateOf(true) } // true = Deuda, false = por cobrar

    // Calculo automatico
    val totalEntradaExtra = listaGastos.filter { it.esEntrada }.sumOf { it.monto }
    val totalGastado = listaGastos.filter { !it.esEntrada }.sumOf { it.monto }
    val totalIngresoQuincena = ingresoQuincena + totalEntradaExtra
    val ahorroQuincena = totalIngresoQuincena - totalGastado
    // Resumen simple de deudas y préstamo
    val totalMisDeudas = cuentasBalance.filter { it.esPasivo }.sumOf { it.montoRestante }
    val totalMeDeben = cuentasBalance.filter { !it.esPasivo }.sumOf { it.montoRestante }


    Column(modifier = modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp)) {
        Text(
            text = "Mi Libro Contable",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        TarjetaResumen(
            nombreQuincena = "Quincena $numeroQuincena",
            ingreso = totalIngresoQuincena,
            gastado = totalGastado,
            ahorroQuincena = ahorroQuincena,
            ahorroAcumulado = ahorroAcumulado
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Resumen simple: solo mis deudas y  Me deben
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Mis deudas",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = totalMisDeudas.formatearMoneda(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Me deben (Préstamos)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = totalMeDeben.formatearMoneda(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        //Seccion 1: Definir ingresos de la quincena
        Row(modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = textoIngreso,
                onValueChange = { nuevoTexto ->
                    // Nos aseguramos de aceptar solo dígitos
                    val soloDigitos = nuevoTexto.filter { it.isDigit() }

                    if (soloDigitos.isEmpty()) {
                        textoIngreso = ""
                        errorLimiteIngreso = false
                    } else {
                        val numero = soloDigitos.toLongOrNull() ?: 0L
                        // Comprobamos si no supera los cien millones
                        if (numero <= 100_000_000) {
                            textoIngreso = soloDigitos
                            errorLimiteIngreso = false
                        } else {
                            // Bloquea escribir más y activa el mensaje de límite
                            errorLimiteIngreso = true
                        }
                    }
                },
                label = {Text(if (ingresoBloqueado) "Ingreso fijado" else "Ingreso Quincena")},
                enabled = !ingresoBloqueado,
                isError = errorLimiteIngreso,
                supportingText = {
                    if (errorLimiteIngreso) {
                        Text(
                            text = "El limite máximo permitido es de \$100.000.000",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val valor = textoIngreso.toIntOrNull()
                    if (valor != null && valor > 0) {
                        ingresoQuincena = valor
                        ingresoBloqueado = true
                        errorLimiteIngreso = false
                        almacenamiento.guardarTodo(
                            numeroQuincena,
                            ingresoQuincena,
                            ingresoBloqueado,
                            ahorroAcumulado,
                            siguienteId,
                            listaGastos,
                            historialQuincenas,
                            cuentasBalance
                        )
                    }
                },
                enabled = !ingresoBloqueado,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(if (ingresoBloqueado) "Fijado" else "Fijar")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selector horizontal de categoria del gasto
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoriaGasto.entries.filter {it != CategoriaGasto.DEUDAS }.forEach { cat ->
                FilterChip(
                    selected = categoriaSeleccionada == cat,
                    onClick = { categoriaSeleccionada = cat },
                    label = { Text(cat.etiqueta) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Seccion 2: Registrar un gasto
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textoDescripcion,
                onValueChange = { textoDescripcion = it },
                label = { Text("Concepto") },
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = textoMontoGasto,
                onValueChange = { nuevo -> textoMontoGasto = nuevo.filter { it.isDigit() } },
                label = { Text("Monto") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.8f)
            )
            Button(
                onClick = {
                    val monto = textoMontoGasto.toIntOrNull()
                    if (textoDescripcion.isNotBlank() && monto != null && monto > 0) {
                        listaGastos.add(
                            0,
                            Gasto(
                                id = siguienteId++,
                                descripcion = textoDescripcion.trim(),
                                monto = monto,
                                categoria = categoriaSeleccionada
                            )
                        )
                        textoDescripcion = ""
                        textoMontoGasto = ""
                        almacenamiento.guardarTodo(
                            numeroQuincena,
                            ingresoQuincena,
                            ingresoBloqueado,
                            ahorroAcumulado,
                            siguienteId,
                            listaGastos,
                            historialQuincenas,
                            cuentasBalance
                        )
                    }
                }
            ) {
                Text("+")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Encabezado de lista y botón de cierre
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Movimientos (${listaGastos.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedButton(
                onClick = {
                    mostrarDialogoCierre = true
                }
            ) {
                Text("Cerrar quincena")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Lista desplazable de gastos
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listaGastos.forEach { gasto -> ItemGasto(gasto = gasto,
                onEditar = {
                    gastoAEditar = gasto
                    textoEditarDescripcion = gasto.descripcion
                    textoEditarMonto = gasto.monto.toString()
                    categoriaAEditar = gasto.categoria
                },
                onEliminar = {
                    listaGastos.remove(gasto)
                    almacenamiento.guardarTodo(
                        numeroQuincena,
                        ingresoQuincena,
                        ingresoBloqueado,
                        ahorroAcumulado,
                        siguienteId,
                        listaGastos,
                        historialQuincenas,
                        cuentasBalance
                    )
                })
            }

            if (historialQuincenas.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Historial de quincena (${historialQuincenas.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    historialQuincenas.forEach { quincena -> ItemQuincenaCerrada(item = quincena) }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Mis deudas y préstamos (${cuentasBalance.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Selector de tipo: Pasivo (Deuda) o Activo (Por cobrar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = esPasivoSeleccionado,
                    onClick = { esPasivoSeleccionado = true },
                    label = { Text("Mi deuda")}
                )
                FilterChip(
                    selected = !esPasivoSeleccionado,
                    onClick = { esPasivoSeleccionado = false },
                    label = { Text("Préstamo que hice") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Formulario para agregar la cuenta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = textoTituloCuenta,
                    onValueChange = { textoTituloCuenta = it },
                    label = { Text("Detalle") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = textoMontoCuenta,
                    onValueChange = { nuevo -> textoMontoCuenta = nuevo.filter { it.isDigit() } },
                    label = { Text("Monto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                Button(
                    onClick = {
                        val monto = textoMontoCuenta.toIntOrNull()
                        if (textoTituloCuenta.isNotBlank() && monto != null && monto > 0) {
                            cuentasBalance.add(
                                0,
                                CuentaBalance(
                                    id = siguienteId++,
                                    titulo = textoTituloCuenta.trim(),
                                    montoTotal = monto,
                                    montoRestante = monto,
                                    esPasivo = esPasivoSeleccionado
                                )
                            )
                            // Si presta plata, sale automaticamente de tu quincena actual
                            if (!esPasivoSeleccionado) {
                                listaGastos.add(
                                    0,
                                    Gasto(
                                        id = siguienteId++,
                                        descripcion = "Préstamo a: ${textoTituloCuenta.trim()}",
                                        monto = monto,
                                        categoria = CategoriaGasto.DEUDAS,
                                        esEntrada = false
                                    )
                                )
                            }

                            textoTituloCuenta = ""
                            textoMontoCuenta = ""
                            almacenamiento.guardarTodo(
                                numeroQuincena,
                                ingresoQuincena,
                                ingresoBloqueado,
                                ahorroAcumulado,
                                siguienteId,
                                listaGastos,
                                historialQuincenas,
                                cuentasBalance
                            )
                        }
                    }
                ) {
                    Text("+")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Listado de deudas y préstamos registrados
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cuentasBalance.forEach { cuenta ->
                    ItemCuentaBalance(
                        cuenta = cuenta,
                        onAbonar = {
                            cuentaAAbonar = cuenta
                            textoMontoAbonado = cuenta.montoRestante.toString()
                        },
                        onEliminar = {
                            cuentasBalance.remove(cuenta)
                            almacenamiento.guardarTodo(
                                numeroQuincena,
                                ingresoQuincena,
                                ingresoBloqueado,
                                ahorroAcumulado,
                                siguienteId,
                                listaGastos,
                                historialQuincenas,
                                cuentasBalance
                            )
                        }
                    )
                }
            }

            // Ventana emergente de conformación antes de cerrar quincena
            if (mostrarDialogoCierre) {
                AlertDialog(
                    onDismissRequest = { mostrarDialogoCierre = false },
                    title = {
                        Text(text = "¿Cerrar quincena $numeroQuincena?")
                    },
                    text = {
                        Text(
                            text = "Se sumará ${ahorroQuincena.formatearMoneda()} a tu ahorro acumulado " +
                            "y se limpiarán los movimientos actuales para iniciar la quincena ${numeroQuincena + 1}."
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                // Guardamos la foto de la quincena que se cierra al principio del historial
                                historialQuincenas.add(
                                    0,
                                    QuincenaCerrada(
                                        numero = numeroQuincena,
                                        ingreso = totalIngresoQuincena,
                                        gastado = totalGastado,
                                        ahorro = ahorroQuincena
                                    )
                                )
                                // Actualizamos ahorro acumulado y reiniciamos las nueva quincena
                                ahorroAcumulado += ahorroQuincena
                                ingresoQuincena = 0
                                ingresoBloqueado = false // Desbloque el boton fijar
                                textoIngreso = ""
                                listaGastos.clear()
                                numeroQuincena += 1
                                // Persistimos todo en el teléfono
                                almacenamiento.guardarTodo(
                                    numeroQuincena,
                                    ingresoQuincena,
                                    ingresoBloqueado,
                                    ahorroAcumulado,
                                    siguienteId,
                                    listaGastos,
                                    historialQuincenas,
                                    cuentasBalance
                                )
                                mostrarDialogoCierre = false
                            }
                        ) {
                            Text("Sí, cerrar")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { mostrarDialogoCierre = false }
                        ) {
                            Text("Cancelar")
                        }
                    }
                )
            }

            // Ventana emergente para editar un gasto existente
            val gastoSeleccionado = gastoAEditar
            if (gastoSeleccionado != null) {
                AlertDialog(
                    onDismissRequest = { gastoAEditar = null },
                    title = {
                        Text(text = "Editar movimiento")
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = textoEditarDescripcion,
                                onValueChange = {textoEditarDescripcion = it},
                                label = { Text("Concepto") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = textoEditarMonto,
                                onValueChange = { nuevo -> textoEditarMonto = nuevo.filter { it.isDigit() }},
                                label = { Text("Monto") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Selector horizontal de categoría dentro del dialogo
                            Text(
                                text = "Categoria",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CategoriaGasto.entries.filter {it != CategoriaGasto.DEUDAS }.forEach { cat ->
                                    FilterChip(
                                        selected = categoriaAEditar == cat,
                                        onClick = { categoriaAEditar = cat },
                                        label = { Text(cat.etiqueta) }
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val nuevoMonto = textoEditarMonto.toIntOrNull()
                                if (textoEditarDescripcion.isNotBlank() && nuevoMonto != null && nuevoMonto > 0) {
                                    val indice = listaGastos.indexOfFirst { it.id == gastoSeleccionado.id }
                                    if (indice != -1) {
                                        // Remplazamos el elemento conservando su mismo id y posicion
                                        listaGastos[indice] = gastoSeleccionado.copy(
                                            descripcion = textoEditarDescripcion.trim(),
                                            monto = nuevoMonto,
                                            categoria = categoriaAEditar
                                        )
                                        almacenamiento.guardarTodo(
                                            numeroQuincena,
                                            ingresoQuincena,
                                            ingresoBloqueado,
                                            ahorroAcumulado,
                                            siguienteId,
                                            listaGastos,
                                            historialQuincenas,
                                            cuentasBalance
                                        )
                                    }
                                    gastoAEditar = null
                                }
                            }
                        ) { Text("Guardar") }
                    },
                    dismissButton = {
                        TextButton(onClick = {gastoAEditar = null}) {
                            Text("Cancelar")
                        }
                    }
                )
            }
        }
    }

    // Ventana emergente para abonar o saldar una cuenta de balance
    val cuentaSeleccionada = cuentaAAbonar
    if (cuentaSeleccionada != null) {
        AlertDialog(
            onDismissRequest = { cuentaAAbonar = null },
            title = {
                Text(
                    text = if (cuentaSeleccionada.esPasivo) {
                        "Abonar a deuda: ${cuentaSeleccionada.titulo}"
                    } else {
                        "Registrar cobro: ${cuentaSeleccionada.titulo}"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saldo pendiente: ${cuentaSeleccionada.montoRestante.formatearMoneda()}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = textoMontoAbonado,
                        onValueChange = { nuevo ->
                            val soloDigitos = nuevo.filter { it.isDigit() }
                            val valor = soloDigitos.toIntOrNull() ?: 0
                            // No permitimos abonar mas de lo que se debe
                            if (soloDigitos.isEmpty() || valor <= cuentaSeleccionada.montoRestante) {
                                textoMontoAbonado = soloDigitos
                            }
                        },
                        label = { Text("Monto abonar") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val abono = textoMontoAbonado.toIntOrNull()
                        if (abono != null && abono > 0 && abono <= cuentaSeleccionada.montoRestante) {
                            val nuevoRestante = cuentaSeleccionada.montoRestante - abono
                            val indice = cuentasBalance.indexOfFirst { it.id == cuentaSeleccionada.id }

                            if (indice != -1) {
                                if (nuevoRestante == 0) {
                                    // Si quedó en $0 la cuenta esta saldada y se retira de pendientes
                                    cuentasBalance.removeAt(indice)
                                } else {
                                    // Si fue abono parcial, actualizamos el saldo restante
                                    cuentasBalance[indice] = cuentaSeleccionada.copy(
                                        montoRestante = nuevoRestante
                                    )
                                }

                                // Si fue el pago de una deuda (Pasivo), lo descontamos automaticamente de la quincena
                                if (cuentaSeleccionada.esPasivo) {
                                    listaGastos.add(
                                        0,
                                        Gasto(
                                            id = siguienteId++,
                                            descripcion = "Abono deuda: ${cuentaSeleccionada.titulo}",
                                            monto = abono,
                                            categoria = CategoriaGasto.DEUDAS,
                                            esEntrada = false
                                        )
                                    )
                                } else {
                                    // Si te pagaron un préstamo (Ativo), entra directo a tu ahorro acumulado
                                    listaGastos.add(
                                        0,
                                        Gasto(
                                            id = siguienteId++,
                                            descripcion = "Abono recibido: ${cuentaSeleccionada.titulo}",
                                            monto = abono,
                                            categoria = CategoriaGasto.DEUDAS,
                                            esEntrada = true
                                        )
                                    )
                                }

                                almacenamiento.guardarTodo(
                                    numeroQuincena,
                                    ingresoQuincena,
                                    ingresoBloqueado,
                                    ahorroAcumulado,
                                    siguienteId,
                                    listaGastos,
                                    historialQuincenas,
                                    cuentasBalance
                                )
                            }
                            cuentaAAbonar = null
                        }
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = {cuentaAAbonar = null}) {
                    Text("Cancelar")
                }
            }
        )
    }
}


@Composable
fun ItemGasto(gasto: Gasto, onEditar: () -> Unit, onEliminar: () -> Unit) {

    // Identificamos si este movimiento fue generado automaticamente desde deudas
    val esAbonoAutomatico = gasto.categoria == CategoriaGasto.DEUDAS
    val colorMonto = if (gasto.esEntrada) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
    val signo = if (gasto.esEntrada) "+" else "-"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (esAbonoAutomatico) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        // Fila horizontal con los 3 indicadores de la quincena
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = if (esAbonoAutomatico) 16.dp else 4.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = gasto.descripcion,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = if (esAbonoAutomatico) {
                        if (gasto.esEntrada) "Préstame ° Entrada automática" else "${gasto.categoria.etiqueta} ° Automático"
                    } else {
                        gasto.categoria.etiqueta
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Monto y botón de papelera agrupados a la derecha
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$signo${gasto.monto.formatearMoneda()}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorMonto
                )
                if (!esAbonoAutomatico) {
                    IconButton(onClick = onEditar) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar gasto",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onEliminar) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar gasto",
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TarjetaResumen(
    nombreQuincena: String,
    ingreso: Int,
    gastado: Int,
    ahorroQuincena: Int,
    ahorroAcumulado: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)) {
            Text(
                text = nombreQuincena,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DatoContable(titulo = "Ingreso", valor = ingreso.formatearMoneda())
                DatoContable(titulo = "Gastado", valor = gastado.formatearMoneda())
                DatoContable(titulo = "Ahorro", valor = ahorroQuincena.formatearMoneda())

            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ahorro acumulado",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = ahorroAcumulado.formatearMoneda(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun DatoContable(titulo: String, valor: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = titulo,
            style = MaterialTheme.typography.labelMedium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = valor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ItemQuincenaCerrada(item: QuincenaCerrada) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quincena ${item.numero}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ahorro: ${item.ahorro.formatearMoneda()}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Ingreso: ${item.ingreso.formatearMoneda()} ° Gastado: ${item.gastado.formatearMoneda()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ItemCuentaBalance(
    cuenta: CuentaBalance,
    onAbonar: () -> Unit,
    onEliminar: () -> Unit
){
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Titulo, tipo y progreso del saldo
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cuenta.titulo,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (cuenta.esPasivo) {
                        "Deuda ° Total: ${cuenta.montoTotal.formatearMoneda()}"
                    } else {
                        "Préstamo ° Total: ${cuenta.montoTotal.formatearMoneda()}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2. Saldo pendiente, botón de abonar y papelera
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = cuenta.montoRestante.formatearMoneda(),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (cuenta.esPasivo) {
                        MaterialTheme.colorScheme.error
                    } else {
                        Color(0xFF2E7D32)
                    }
                )
                TextButton(onClick = onAbonar) {
                    Text(if (cuenta.esPasivo) "Pagar" else "Cobrar")
                }
                IconButton(onClick = onEliminar) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar cuenta",
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}