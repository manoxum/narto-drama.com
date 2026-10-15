package studio.narto.android.detail

import android.content.Context
import android.content.Intent
import studio.narto.android.model.Series

object SeriesShare {
    fun link(series: Series) = "https://narto.local.com/#series/" + java.net.URLEncoder.encode("series:${series.slug}", "UTF-8").replace("+", "%20")
    fun text(series: Series) = "${series.title}\n${link(series)}"
    fun send(context: Context, series: Series) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text(series))
        runCatching { context.startActivity(Intent.createChooser(intent, "Partilhar série").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { android.widget.Toast.makeText(context, "Partilha indisponível neste dispositivo.", android.widget.Toast.LENGTH_SHORT).show() }
    }
}
