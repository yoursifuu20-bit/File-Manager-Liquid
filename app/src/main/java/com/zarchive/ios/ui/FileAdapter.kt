package com.zarchive.ios.ui

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.zarchive.ios.R
import com.zarchive.ios.glass.LiquidAnimationHelper
import com.zarchive.ios.glass.LiquidGlassConfig
import com.zarchive.ios.glass.LiquidGlassHelper
import com.zarchive.ios.model.FileItem
import com.zarchive.ios.util.FormatUtils

class FileAdapter(
    private val onClick: (FileItem) -> Unit,
    private val onLongClick: (FileItem) -> Unit,
    private val onIconClick: (FileItem) -> Unit
) : RecyclerView.Adapter<FileAdapter.VH>() {

    var items: List<FileItem> = emptyList()
    var selectedPaths: Set<String> = emptySet()
    var viewMode: String = "detail"
    var showSize: Boolean = true
    var showDate: Boolean = true
    var showThumbnails: Boolean = true
    lateinit var glassConfig: LiquidGlassConfig

    private var lastAnimatedPos = -1

    fun submit(newItems: List<FileItem>) {
        items = newItems
        lastAnimatedPos = -1
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = when (viewMode) {
        "compact" -> 1
        "grid" -> 2
        else -> 0
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val layoutId = when (viewType) {
            1 -> R.layout.item_file_compact
            2 -> R.layout.item_file_grid
            else -> R.layout.item_file_detail
        }
        val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
        return VH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val isSelected = item.path in selectedPaths

        holder.tvName.text = item.name
        holder.tvSize.text = when {
            item.isParent -> "Parent directory"
            item.isDirectory -> "Folder"
            showSize -> FormatUtils.formatSize(item.size)
            else -> ""
        }
        holder.tvDate.text = if (showDate && !item.isParent) FormatUtils.formatDate(item.lastModified) else ""

        // Bind icon or lightweight image thumbnail
        when {
            item.isParent -> holder.ivIcon.setImageResource(R.drawable.ic_up_dir)
            item.isDirectory -> holder.ivIcon.setImageResource(R.drawable.ic_folder)
            item.isArchive -> holder.ivIcon.setImageResource(R.drawable.ic_archive)
            item.isApk || item.isSplitApk -> holder.ivIcon.setImageResource(R.drawable.ic_apk)
            item.isAudio -> holder.ivIcon.setImageResource(R.drawable.ic_audio)
            item.isVideo -> holder.ivIcon.setImageResource(R.drawable.ic_video)
            item.isImage -> {
                if (showThumbnails && !item.isArchiveEntry && item.file.exists()) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                    val bmp = runCatching { BitmapFactory.decodeFile(item.path, opts) }.getOrNull()
                    if (bmp != null) holder.ivIcon.setImageBitmap(bmp)
                    else holder.ivIcon.setImageResource(R.drawable.ic_image)
                } else {
                    holder.ivIcon.setImageResource(R.drawable.ic_image)
                }
            }
            else -> holder.ivIcon.setImageResource(R.drawable.ic_file)
        }

        // Apply Liquid Glass card surface
        LiquidGlassHelper.applyCardGlass(holder.root, glassConfig, selected = isSelected)
        LiquidAnimationHelper.attachClickAnimation(holder.root, glassConfig)

        if (position > lastAnimatedPos) {
            LiquidAnimationHelper.animateItemReveal(holder.root, position, glassConfig)
            lastAnimatedPos = position
        }

        holder.root.setOnClickListener { onClick(item) }
        holder.root.setOnLongClickListener {
            onLongClick(item)
            true
        }
        holder.ivIcon.setOnClickListener {
            if (!item.isParent) onIconClick(item) else onClick(item)
        }
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val root: View = view.findViewById(R.id.itemRoot)
        val ivIcon: ImageView = view.findViewById(R.id.ivIcon)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvSize: TextView = view.findViewById(R.id.tvSize)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
    }
}
