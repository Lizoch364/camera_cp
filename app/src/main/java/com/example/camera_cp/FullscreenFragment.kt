package com.example.camera_cp

import android.os.Bundle
import androidx.fragment.app.Fragment
import com.example.camera_cp.databinding.FullscreenFragmentBinding
import android.net.Uri
import android.view.View
import android.widget.MediaController
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import java.io.File

class FullscreenFragment : Fragment(R.layout.fullscreen_fragment) {

    private var _binding: FullscreenFragmentBinding? = null
    private val binding: FullscreenFragmentBinding
        get() = _binding ?: throw RuntimeException()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FullscreenFragmentBinding.bind(view)

        val filePath = arguments?.getString("filePath") ?: return
        val file = File(filePath)

        if (!file.exists()) {
            Toast.makeText(requireContext(), "File not found", Toast.LENGTH_SHORT).show()
            requireActivity().onBackPressed()
            return
        }

        val closeBtn = binding.closeBtn
        closeBtn.setOnClickListener {
            findNavController().navigate(R.id.action_fullscreenFragment_to_galleryFragment)
        }

        if (file.name.endsWith(".mp4")) {
            showVideo(file)
        } else {
            showImage(file)
        }
    }

    private fun showImage(file: File) {
        binding.fullscreenImageView.visibility = View.VISIBLE
        binding.fullscreenVideoView.visibility = View.GONE

        Glide.with(requireContext())
            .load(file)
            .fitCenter()
            .into(binding.fullscreenImageView)
    }

    private fun showVideo(file: File) {
        binding.fullscreenImageView.visibility = View.GONE
        binding.fullscreenVideoView.visibility = View.VISIBLE

        val videoView = binding.fullscreenVideoView
        val mediaController = MediaController(requireContext())
        mediaController.setAnchorView(videoView)

        videoView.setMediaController(mediaController)
        videoView.setVideoURI(Uri.fromFile(file))
        videoView.requestFocus()
        videoView.start()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}