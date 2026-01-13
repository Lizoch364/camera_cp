package com.example.camera_cp

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.example.camera_cp.databinding.GalleryFragmentBinding
import android.app.AlertDialog
import android.util.Log
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import java.io.File

class GalleryFragment : Fragment(R.layout.gallery_fragment) {

    private var _binding: GalleryFragmentBinding? = null
    private val binding: GalleryFragmentBinding
        get() = _binding ?: throw RuntimeException()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = GalleryFragmentBinding.bind(view)

        loadMediaFiles()

        val cameraBtn = binding.cameraBtn
        cameraBtn.setOnClickListener {
            findNavController().navigate(R.id.action_galleryFragment_to_cameraFragment)
        }
    }

    private fun loadMediaFiles() {
        val mediaDir = requireContext().externalMediaDirs.firstOrNull()
        if (mediaDir == null || !mediaDir.exists()) {
            Toast.makeText(requireContext(), "No media files found", Toast.LENGTH_SHORT).show()
            return
        }

        val files = mediaDir.listFiles()
        val mediaFiles = if (files != null) {
            files.filter { file ->
                file.isFile && (file.name.endsWith(".jpg") || file.name.endsWith(".mp4"))
            }.sortedByDescending { it.lastModified() }
        } else {
            emptyList<File>()
        }

        if (mediaFiles.isEmpty()) {
            Toast.makeText(requireContext(), "No media files", Toast.LENGTH_SHORT).show()
        }

        val recyclerView = binding.recyclerView
        recyclerView.layoutManager = GridLayoutManager(requireContext(), 3)

        recyclerView.adapter = MediaAdapter(
            mediaFiles.toList(),
            onItemClick = { file ->
                openFullscreen(file)
            },
            onItemLongClick = { file ->
                showDeleteDialog(file)
                true
            }
        )
    }

    private fun openFullscreen(file: File) {
        try {
            findNavController().navigate(
                R.id.action_galleryFragment_to_fullscreenFragment,
                Bundle().apply {
                    putString("filePath", file.absolutePath)
                }
            )
        } catch (e: Exception) {
            Log.e("GalleryFragment", "Navigation failed: ${e.message}")
        }
    }

    private fun showDeleteDialog(file: File) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete file")
            .setMessage("Delete ${file.name}?")
            .setPositiveButton("Delete") { _, _ ->
                if (file.delete()) {
                    Toast.makeText(requireContext(), "File deleted", Toast.LENGTH_SHORT).show()
                    loadMediaFiles()
                } else {
                    Toast.makeText(requireContext(), "Failed to delete", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}