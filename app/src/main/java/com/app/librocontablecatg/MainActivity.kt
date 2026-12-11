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
import com.app.librocontablecatg.ui.theme.LibroContableCATGTheme
import org.json.JSONArray
import org.json.JSONObject


data class Gasto(
    val id: Int,
    val descripcion: String,
    val monto: Int
)

class AlamacenamientoContable(context: Context) {
    private val prefs = context.getSharedPreferences("libro_contable_prefs", Context.MODE_PRIVATE)

    fun guardarTodo(
        numeroQuincena: Int,
        ingresoQuincea: Int,
        ahorroAcumulado: Int,
        siguienteId: Int,
        gastos: List<Gasto>
    ) {
        val jsonArray = JSONArray()
        for(gasto in gastos) {
            val obj = JSONObject().apply {
                put("id", gasto.id)
                put("descripcion", gasto.descripcion)
                put("monto", gasto.monto)
            }
            jsonArray.put(obj)
        }

        prefs.edit()
            .putInt("numero_quincena", numeroQuincena)
            .putInt("ingreso_quincena", ingresoQuincea)
            .putInt("ahorro_acumulado", ahorroAcumulado)
            .putInt("siguiente_id", siguienteId)
            .putString("lista_gastos", jsonArray.toString()).apply()
    }

    fun cargarNumeroQuincena(): Int = prefs.getInt("numero_quincena", 1)
    fun cargarIngresoQuincena(): Int = prefs.getInt("ingreso_quincena", 0)
    fun cargarAhorroAcumulado(): Int = prefs.getInt("ahorro_acumulado", 0)
    fun cargarSiguienteId(): Int = prefs.getInt("siguiente_id", 1)

    fun cargarGastos(): List<Gasto> {
        val textoJson = prefs.getString("lista_gastos", null) ?: return emptyList()
        val jsonArray = JSONArray(textoJson)
        val resultado = mutableStateListOf<Gasto>()
        for(i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            resultado.add(
                Gasto(
                    id = obj.getInt("id"),
                    descripcion = obj.getString("descripcion"),
                    monto = obj.getInt("monto")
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
    var ahorroAcumulado by remember { mutableIntStateOf(almacenamiento.cargarAhorroAcumulado()) }
    var siguienteId by remember { mutableIntStateOf(almacenamiento.cargarSiguienteId()) }
    val listaGastos = remember { mutableStateListOf<Gasto>().apply { addAll(almacenamiento.cargarGastos()) } }

    // Estado de los campos de texto
    var textoIngreso by remember { mutableStateOf("") }
    var textoDescripcion by remember { mutableStateOf("") }
    var textoMontoGasto by remember { mutableStateOf("") }

    // Calculo automatico
    val totalGastado = listaGastos.sumOf { it.monto }
    val ahorroQuincena = ingresoQuincena - totalGastado

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            text = "Mi Libro Contable",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        TarjetaResumen(
            nombreQuincena = "Quincena $numeroQuincena",
            ingreso = ingresoQuincena,
            gastado = totalGastado,
            ahorroQuincena = ahorroQuincena,
            ahorroAcumulado = ahorroAcumulado
        )

        Spacer(modifier = Modifier.height(16.dp))

        //Seccion 1: Definir ingresos de la quincena
        Row(modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textoIngreso,
                onValueChange = {textoIngreso = it},
                label = {Text("Ingreso Quincena")},
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val valor = textoIngreso.toIntOrNull()
                    if (valor != null && valor > 0) {
                        ingresoQuincena = valor
                        textoIngreso = ""
                        almacenamiento.guardarTodo(
                            numeroQuincena,
                            ingresoQuincena,
                            ahorroAcumulado,
                            siguienteId,
                            listaGastos
                        )
                    }
                }
            ) {
                Text("Fijar")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
                onValueChange = { textoMontoGasto = it },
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
                                monto = monto
                            )
                        )
                        textoDescripcion = ""
                        textoMontoGasto = ""
                        almacenamiento.guardarTodo(
                            numeroQuincena,
                            ingresoQuincena,
                            ahorroAcumulado,
                            siguienteId,
                            listaGastos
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
                    ahorroAcumulado += ahorroQuincena
                    ingresoQuincena = 0
                    listaGastos.clear()
                    numeroQuincena += 1
                    almacenamiento.guardarTodo(
                        numeroQuincena,
                        ingresoQuincena,
                        ahorroAcumulado,
                        siguienteId,
                        listaGastos
                    )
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
            listaGastos.forEach { gasto -> ItemGasto(gasto = gasto)
            }
        }
    }
}


@Composable
fun ItemGasto(gasto: Gasto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {          // Fila horizontal con los 3 indicadores de la quincena
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = gasto.descripcion,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "-\$${gasto.monto}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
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
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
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
                DatoContable(titulo = "Ingreso", valor = "\$$ingreso")
                DatoContable(titulo = "Gastado", valor = "\$$gastado")
                DatoContable(titulo = "Ahorro", valor = "\$$ahorroQuincena")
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
                    text = "\$$ahorroAcumulado",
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