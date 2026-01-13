package com.example.camera_cp

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.camera_cp.databinding.VideoFragmentBinding
import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class VideoFragment : Fragment(R.layout.video_fragment) {

    private var _binding: VideoFragmentBinding? = null
    private val binding: VideoFragmentBinding
        get() = _binding ?: throw RuntimeException()

    private lateinit var cameraSelector: CameraSelector
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private lateinit var videoCaptureExecutor: ExecutorService
    private var isRecording = false
    private var recordingStartTime: Long = 0

    private var currentVideoFile: File? = null
    private var isSwitchingCamera = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = VideoFragmentBinding.bind(view)

        cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        videoCaptureExecutor = Executors.newSingleThreadExecutor()

        checkPermissions()

        binding.recordBtn.setOnClickListener {
            if (isRecording) {
                stopRecording()
            } else {
                startRecording()
            }
        }

        binding.photoBtn.setOnClickListener {
            findNavController().navigate(R.id.action_videoFragment_to_cameraFragment)
        }

        binding.galleryBtn.setOnClickListener {
            findNavController().navigate(R.id.action_videoFragment_to_galleryFragment)
        }

        binding.switchBtn.setOnClickListener {
            if (isRecording) {
                isSwitchingCamera = true

                cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                recording?.stop()
            } else {
                cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                startCamera()
            }
        }
    }

    private fun checkPermissions() {
        val cameraPermission = Manifest.permission.CAMERA
        val audioPermission = Manifest.permission.RECORD_AUDIO

        val hasCameraPermission = ContextCompat.checkSelfPermission(
            requireContext(),
            cameraPermission
        ) == PackageManager.PERMISSION_GRANTED

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            requireContext(),
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED


        if (hasCameraPermission && hasAudioPermission) {
            startCamera()
        } else {
            permissionLauncher.launch(arrayOf(cameraPermission, audioPermission))
            startCamera()
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] ?: false
        val audioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false

        if (cameraGranted && audioGranted) {
            startCamera()
        } else {
            Log.e("VideoFragment", "Permissions denied")
            Toast.makeText(
                requireContext(),
                "Camera and microphone permissions are required",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()

                cameraProvider.unbindAll()

                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(binding.preview.surfaceProvider)
                    }

                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                    .build()

                videoCapture = VideoCapture.withOutput(recorder)

                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner,
                    cameraSelector,
                    preview,
                    videoCapture
                )

                if (isSwitchingCamera) {
                    binding.root.postDelayed({
                        if (isSwitchingCamera) {
                            startRecording()
                        }
                    }, 300)
                }

            } catch (e: Exception) {
                Log.e("VideoFragment", "Camera start failed: ${e.message}", e)
                Toast.makeText(
                    requireContext(),
                    "Failed to start camera: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()

                isSwitchingCamera = false
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun startRecording() {
        if (videoCapture == null) {
            Toast.makeText(requireContext(), "Camera not ready", Toast.LENGTH_SHORT).show()
            isSwitchingCamera = false
            return
        }

        val videoFile = if (currentVideoFile != null && isSwitchingCamera) {
            currentVideoFile!!
        } else {
            val mediaDir = requireContext().externalMediaDirs.firstOrNull()
            if (mediaDir == null) {
                Toast.makeText(requireContext(), "Cannot access storage", Toast.LENGTH_SHORT).show()
                isSwitchingCamera = false
                return
            }

            val fileName = "VIDEO_${System.currentTimeMillis()}.mp4"
            File(mediaDir, fileName).also { currentVideoFile = it }
        }

        val outputOptions = FileOutputOptions.Builder(videoFile).build()

        recording = videoCapture!!.output
            .prepareRecording(requireContext(), outputOptions)
            .apply {
                if (ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    withAudioEnabled()
                }
            }
            .start(ContextCompat.getMainExecutor(requireContext())) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        isRecording = true
                        recordingStartTime = SystemClock.elapsedRealtime()

                        updateUIForRecording(true)
                        startTimer()

                        isSwitchingCamera = false
                    }
                    is VideoRecordEvent.Finalize -> {
                        isRecording = false

                        if (!isSwitchingCamera) {
                            currentVideoFile = null
                        }

                        updateUIForRecording(false)

                        if (event.hasError()) {
                            Log.e("VideoFragment", "Recording failed: ${event.error}")
                            videoFile.delete()
                            isSwitchingCamera = false
                        }

                        if (isSwitchingCamera) {
                            binding.root.post {
                                startCamera()
                            }
                        }
                    }
                }
            }
    }

    private fun updateUIForRecording(recording: Boolean) {
        requireActivity().runOnUiThread {
            if (recording) {
                binding.recordBtn.setBackgroundResource(R.drawable.round_record_button_recording)
                binding.timerText.visibility = View.VISIBLE
            } else {
                binding.recordBtn.setBackgroundResource(R.drawable.round_record_button)
                binding.timerText.visibility = View.GONE
            }
        }
    }

    private fun startTimer() {
        binding.timerText.post(object : Runnable {
            override fun run() {
                if (isRecording) {
                    val elapsedMillis = SystemClock.elapsedRealtime() - recordingStartTime
                    val seconds = (elapsedMillis / 1000) % 60
                    val minutes = (elapsedMillis / (1000 * 60)) % 60
                    val timeString = String.format("%02d:%02d", minutes, seconds)

                    binding.timerText.text = timeString
                    binding.timerText.postDelayed(this, 1000)
                }
            }
        })
    }

    private fun stopRecording() {
        if (isRecording && recording != null) {
            isSwitchingCamera = false
            recording!!.stop()
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isRecording) {
            stopRecording()
        }
        videoCaptureExecutor.shutdown()
    }
}