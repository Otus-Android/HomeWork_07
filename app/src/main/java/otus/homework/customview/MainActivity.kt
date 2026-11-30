package otus.homework.customview

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Toast
import kotlinx.serialization.json.Json

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<PieChartView>(R.id.pie_chart_view).apply {
            val json =
                context.resources.openRawResource(R.raw.payload).bufferedReader()
                    .use { it.readText() }
            val data = Json.decodeFromString<List<ExpensesDto>>(json)
            val sectors = data.groupBy { it.category }.map { (key, value) ->
                PieChartView.Sector(
                    name = key,
                    value = value.sumOf { it.amount }
                )
            }
            onSectorClickedListener = PieChartView.OnSectorClicked { _, s ->
                Toast.makeText(this@MainActivity, s.toString(), Toast.LENGTH_SHORT).show()
            }
            values = sectors
        }
    }
}