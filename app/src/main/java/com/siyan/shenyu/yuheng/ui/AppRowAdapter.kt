package com.siyan.shenyu.yuheng.ui

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.siyan.shenyu.yuheng.R
import com.siyan.shenyu.yuheng.data.IconLoader
import com.siyan.shenyu.yuheng.model.AppEntry
import com.siyan.shenyu.yuheng.model.Row
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** RecyclerView 版列表：字母标头 + 应用行，图标后台解码后按 tag 回填。 */
class AppRowAdapter(
    private val activity: Activity,
    var iconPx: Int,
    private val onClick: (AppEntry) -> Unit,
    private val onLongClick: (AppEntry) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    /** 是否显示徽标 */
    var showBadges: Boolean = true
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    /** 包名 → 未读数，来自通知监听服务 */
    var badgeCounts: Map<String, Int> = emptyMap()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    private val rows = ArrayList<Row>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun submit(list: List<Row>) {
        rows.clear()
        rows.addAll(list)
        notifyDataSetChanged()
    }

    fun appAt(position: Int): AppEntry? = (rows.getOrNull(position) as? Row.App)?.entry

    fun sectionAt(position: Int): String? {
        for (i in position downTo 0) {
            (rows.getOrNull(i) as? Row.Header)?.let { return it.letter }
        }
        return rows.firstOrNull()
            ?.let { if (it is Row.Header) it.letter else null }
    }

    fun dispose() = scope.cancel()

    override fun getItemCount(): Int = rows.size

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is Row.Header) TYPE_HEADER else TYPE_APP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(activity)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(inflater.inflate(R.layout.item_letter_header, parent, false))
        } else {
            AppHolder(inflater.inflate(R.layout.item_app_row, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.Header -> (holder as HeaderHolder).bind(row.letter)
            is Row.App -> (holder as AppHolder).bind(row.entry)
        }
    }

    inner class HeaderHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val label: TextView = view.findViewById(R.id.letter)
        fun bind(letter: String) {
            label.text = letter
        }
    }

    inner class AppHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val icon: ImageView = view.findViewById(R.id.icon)
        private val label: TextView = view.findViewById(R.id.label)
        private val badge: TextView = view.findViewById(R.id.badge)

        fun bind(entry: AppEntry) {
            label.text = entry.label
            val count = badgeCounts[entry.pkg] ?: 0
            badge.text = if (count > 9) "9+" else count.toString()
            badge.visibility = if (showBadges && count > 0) View.VISIBLE else View.GONE
            icon.tag = entry.key
            icon.setImageDrawable(null)
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { IconLoader.load(activity, entry, iconPx) }
                if (icon.tag == entry.key) icon.setImageBitmap(bmp)
            }
            itemView.setOnClickListener { onClick(entry) }
            itemView.setOnLongClickListener {
                onLongClick(entry)
                true
            }
        }
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_APP = 1
    }
}
