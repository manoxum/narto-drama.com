package studio.narto.android.screen

import android.content.Context
import android.app.AlertDialog
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import java.text.DateFormat
import java.util.Date
import studio.narto.android.R
import studio.narto.android.pairing.DeviceVault

class PairingScreen(context: Context, vault: DeviceVault, close: () -> Unit, scan: () -> Unit,
    sync: () -> Unit, forget: () -> Unit) {
    val root = Theme.column(context).apply { setBackgroundColor(Theme.background) }
    init {
        val connected = vault.origin() != null
        val pending = vault.code().isNotEmpty()
        val header = Theme.row(context)
        header.addView(Controls.icon(context, R.drawable.ic_back, "Voltar", action = close))
        header.addView(Theme.text(context, "Web", 20f).apply {
            typeface = Theme.weight(Theme.body(context), 600); gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(Controls.icon(context, R.drawable.ic_info, "Ajuda para emparelhar") {
            AlertDialog.Builder(context).setTitle("Como emparelhar")
                .setMessage("1. Abre narto.local.com e escolhe Emparelhar.\n\n2. Lê o QR aqui.\n\n3. Confirma o código nos dois ecrãs.\n\nUsa a mesma rede Wi-Fi. O histórico fica guardado neste dispositivo.")
                .setPositiveButton("Fechar", null).show()
        })
        root.addView(header)
        val content = Theme.column(context).apply { gravity = Gravity.CENTER }
        content.addView(ImageView(context).apply {
            setImageResource(if (connected && !pending) R.drawable.ic_check else R.drawable.ic_qr)
            setColorFilter(Theme.accent); importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            val p = Theme.dp(context, 24); setPadding(p, p, p, p)
            background = Theme.rounded(Theme.panel, Theme.dp(context, 28).toFloat())
        }, LinearLayout.LayoutParams(Theme.dp(context, 120), Theme.dp(context, 120)))
        content.addView(Theme.space(context, 24))
        content.addView(Theme.title(context, when { pending -> vault.code(); connected -> "Ligado"; else -> "Ligar à web" }).apply {
            textSize = if (pending) 40f else 28f; gravity = Gravity.CENTER
        })
        content.addView(Theme.text(context, if (pending) "Confirma este código na web" else
            vault.origin()?.removePrefix("https://") ?: "narto.local.com", 13f, Theme.muted).apply { gravity = Gravity.CENTER })
        content.addView(Theme.space(context, 24))
        if (!connected) {
            content.addView(Controls.action(context, R.drawable.ic_qr, "Ler QR", true, scan), LinearLayout.LayoutParams(-1, -2))
            content.addView(Theme.space(context, 12))
            content.addView(Theme.text(context, "Mesma rede Wi-Fi", 12f, Theme.muted))
        } else {
            content.addView(Controls.action(context, if (pending) R.drawable.ic_check else R.drawable.ic_sync,
                if (pending) "Confirmar" else "Sincronizar", true, sync), LinearLayout.LayoutParams(-1, -2))
            if (vault.synced() > 0) content.addView(Theme.text(context,
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(vault.synced())), 12f, Theme.muted).apply {
                    contentDescription = "Última sincronização: $text"
                })
            content.addView(Theme.space(context, 16))
            val actions = Theme.row(context).apply { gravity = Gravity.CENTER }
            actions.addView(Controls.icon(context, R.drawable.ic_qr, "Emparelhar outro dispositivo", action = scan))
            actions.addView(Theme.space(context, 16))
            actions.addView(Controls.icon(context, R.drawable.ic_unlink, "Desligar da web") {
                AlertDialog.Builder(context).setTitle("Desligar da web?")
                    .setMessage("O histórico fica neste dispositivo.")
                    .setNegativeButton("Cancelar", null).setPositiveButton("Desligar") { _, _ -> forget() }.show()
            })
            content.addView(actions)
        }
        root.addView(Theme.scroll(context, content), LinearLayout.LayoutParams(-1, 0, 1f))
    }
}
