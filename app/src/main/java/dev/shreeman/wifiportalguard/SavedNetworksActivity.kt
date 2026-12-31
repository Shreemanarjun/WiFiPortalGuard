package dev.shreeman.wifiportalguard

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.TextView

/** Lists the networks this app saved as suggestions; FORGET removes one. */
class SavedNetworksActivity : Activity() {

    private lateinit var listView: ListView
    private lateinit var emptyView: TextView
    private lateinit var adapter: SavedAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_saved)
        listView = findViewById(R.id.saved_list)
        emptyView = findViewById(R.id.saved_empty)
        adapter = SavedAdapter()
        listView.adapter = adapter
        findViewById<View>(R.id.saved_done).setOnClickListener { finish() }
        findViewById<View>(R.id.saved_back).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val ssids = WifiConnector.savedSsids(this)
        adapter.setData(ssids)
        emptyView.visibility = if (ssids.isEmpty()) View.VISIBLE else View.GONE
        listView.visibility = if (ssids.isEmpty()) View.GONE else View.VISIBLE
    }

    private inner class SavedAdapter : BaseAdapter() {
        private var items: List<String> = emptyList()

        fun setData(data: List<String>) {
            items = data
            notifyDataSetChanged()
        }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): String = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(R.layout.item_saved, parent, false)
            val ssid = items[position]
            view.findViewById<TextView>(R.id.saved_ssid).text = ssid
            view.findViewById<View>(R.id.saved_forget).setOnClickListener {
                WifiConnector.forget(this@SavedNetworksActivity, ssid)
                TileRefresh.refresh(this@SavedNetworksActivity)
                refresh()
            }
            return view
        }
    }
}
