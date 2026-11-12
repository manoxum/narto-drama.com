package studio.narto.android.detail

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import studio.narto.android.model.Series

object SeriesSource {
    fun link(series: Series): String {
        require(series.slug.matches(Regex("[a-z0-9][a-z0-9-]{0,199}")))
        return "https://narto-drama.com/detail/watch/${series.slug}?lang=pt-PT"
    }
    fun open(context: Context, series: Series) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link(series)))
                .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(context, "Não foi possível abrir o navegador.", Toast.LENGTH_SHORT).show() }
    }
}
