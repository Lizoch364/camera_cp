package com.example.camera_cp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

class MediaAdapter(
    private val mediaFiles: List<File>,
    private val onItemClick: (File) -> Unit,
    private val onItemLongClick: (File) -> Boolean
) : RecyclerView.Adapter<MediaAdapter.MediaViewHolder>() {

    class MediaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view.findViewById(R.id.imageView)
        val typeLabel: TextView = view.findViewById(R.id.typeLabel)
        val dateLabel: TextView = view.findViewById(R.id.dateLabel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_gallery, parent, false)
        return MediaViewHolder(view)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        val file = mediaFiles[position]
        val isVideo = file.name.endsWith(".mp4")

        Glide.with(holder.imageView.context)
                .load(file)
                .centerCrop()
                .into(holder.imageView)

        holder.typeLabel.text = if (isVideo) "VIDEO" else "PHOTO"

        val date = SimpleDateFormat("dd.MM.yy HH:mm", Locale.getDefault())
            .format(file.lastModified())
        holder.dateLabel.text = date

        holder.itemView.setOnClickListener { onItemClick(file) }
        holder.itemView.setOnLongClickListener { onItemLongClick(file) }
    }

    override fun getItemCount() = mediaFiles.size
}