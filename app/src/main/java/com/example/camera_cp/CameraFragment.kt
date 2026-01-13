package com.example.camera_cp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.View
import kotlin.math.sqrt
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.camera.core.CameraInfoUnavailableException
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.camera_cp.databinding.CameraFragmentBinding
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.ExecutorService
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.android.material.snackbar.Snackbar
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraInfo

class CameraFragment : Fragment(R.layout.camera_fragment){
    private var _binding: CameraFragmentBinding? = null
    private val binding: CameraFragmentBinding
        get() = _binding ?: throw RuntimeException()

    private lateinit var cameraProviderFuture: ListenableFuture<ProcessCameraProvider>
    private lateinit var cameraSelector: CameraSelector
    private var imageCapture: ImageCapture? = null
    private lateinit var imageCaptureExecutor: ExecutorService

    private lateinit var cameraControl: CameraControl
    private lateinit var cameraInfo: CameraInfo

    private var scaleFactor = 1.0f
    private var lastTouchDistance = 0f

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = CameraFragmentBinding.bind(view)

        cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        imageCaptureExecutor = Executors.newSingleThreadExecutor()
//        cameraPermissionResult.launch(android.Manifest.permission.CAMERA)

        checkPermissions()

        val takeBtn = binding.imgCaptureBtn
        takeBtn.setOnClickListener {
            takePhoto()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                animateFlash()
            }
        }

        val galleryBtn = binding.galleryBtn
        galleryBtn.setOnClickListener {
            findNavController().navigate(R.id.action_cameraFragment_to_galleryFragment)
        }

        val videoBtn = binding.videoBtn
        videoBtn.setOnClickListener {
            findNavController().navigate(R.id.action_cameraFragment_to_videoFragment)
        }

        val switchBtn = binding.switchBtn
        switchBtn.setOnClickListener {
            cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            startCamera()
        }

        setupPinchToZoom()
    }

    override fun onDestroy() {
        super.onDestroy()
        imageCaptureExecutor.shutdown()
    }

//    @RequiresApi(Build.VERSION_CODES.M)
//    private val cameraPermissionResult =
//        registerForActivityResult(ActivityResultContracts.RequestPermission()) { permissionGranted ->
//            if (permissionGranted) {
//                startCamera()
//            } else {
//                Snackbar.make(
//                    binding.root,
//                    "The camera permission is necessary",
//                    Snackbar.LENGTH_INDEFINITE
//                ).show()
//            }
//        }

    private fun startCamera() {
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(binding.preview.surfaceProvider)
        }
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            imageCapture = ImageCapture.Builder().build()

            try {
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(viewLifecycleOwner, cameraSelector, preview, imageCapture)
                cameraControl = camera.cameraControl
                cameraInfo = camera.cameraInfo

            } catch (e: Exception) {
                Log.d("CameraFragment", "Use case binding failed")
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun takePhoto() {
        imageCapture?.let {
            val context = requireContext()
            val fileName = "PHOTO_${System.currentTimeMillis()}.jpg"
            val file = File(context.externalMediaDirs.firstOrNull(), fileName)
            val outputFileOptions = ImageCapture.OutputFileOptions.Builder(file).build()
            //setMetadata(metadata)
            it.takePicture(
                outputFileOptions,
                imageCaptureExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        Log.i("CameraFragment", "The image has been saved in ${file.toUri()}")
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Toast.makeText(
                            binding.root.context,
                            "Error taking photo",
                            Toast.LENGTH_LONG
                        ).show()
                        Log.e("CameraFragment", "Error taking photo:$exception")
                    }
                })
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun animateFlash() {
        binding.root.postDelayed({
            binding.root.foreground = ColorDrawable(Color.WHITE)
            binding.root.postDelayed({
                binding.root.foreground = null
            }, 50)
        }, 100)
    }

    private fun handleTouchFocus(x: Float, y: Float) {
        val meteringPointFactory = binding.preview.meteringPointFactory
        val point = meteringPointFactory.createPoint(x, y)
        try {
            val meteringAction = FocusMeteringAction.Builder(point,
                FocusMeteringAction.FLAG_AF)
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build()

            cameraControl.startFocusAndMetering(meteringAction)

            showFocusIndicator(x, y)

        } catch (e: CameraInfoUnavailableException) {
            Log.e("CameraFragment", "Camera not ready for focus", e)
        } catch (e: Exception) {
            Log.e("CameraFragment", "Failed to focus", e)
        }
    }

    private fun showFocusIndicator(x: Float, y: Float) {
        val focusView = View(requireContext()).apply {
            layoutParams = FrameLayout.LayoutParams(200, 200).apply {
                leftMargin = (x - 100).toInt()
                topMargin = (y - 100).toInt()
            }
            background = ContextCompat.getDrawable(requireContext(),
                R.drawable.focus_indicator)
        }

        binding.preview.addView(focusView)

        focusView.postDelayed({
            binding.preview.removeView(focusView)
        }, 500)
    }

    private fun setupPinchToZoom() {
        binding.preview.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount == 2) lastTouchDistance = getDistance(event)
                }

                MotionEvent.ACTION_MOVE -> {
                    when (event.pointerCount) {
                        2 -> handlePinchZoom(event)
                        1 -> handleTouchFocus(event.x, event.y)
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    lastTouchDistance = 0f
                }
            }
            true
        }
    }

    private fun handlePinchZoom(event: MotionEvent) {
        if (!::cameraControl.isInitialized || lastTouchDistance <= 0) return

        val newDistance = getDistance(event)
        val delta = newDistance / lastTouchDistance
        scaleFactor = (scaleFactor * delta).coerceIn(1f, 10f)

        cameraInfo.zoomState.value?.let { zoomState ->
            val minZoom = zoomState.minZoomRatio
            val maxZoom = zoomState.maxZoomRatio
            val normalizedFactor = (scaleFactor - 1f) / 9f
            val newZoom = (minZoom + (maxZoom - minZoom) * normalizedFactor)
                .coerceIn(minZoom, maxZoom)

            try {
                cameraControl.setZoomRatio(newZoom)
            } catch (e: Exception) {
                Log.e("CameraFragment", "Pinch zoom failed", e)
            }
        }

        lastTouchDistance = newDistance
    }

    private fun getDistance(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    private fun checkPermissions() {
        val cameraPermission = Manifest.permission.CAMERA

        val hasCameraPermission = ContextCompat.checkSelfPermission(
            requireContext(),
            cameraPermission
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCameraPermission) {
            startCamera()
        } else {
            Log.e("CameraFragment", "Requesting permissions")
            permissionLauncher.launch(arrayOf(cameraPermission))
            startCamera()
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] ?: false

        if (cameraGranted) {
            startCamera()
        } else {
            Log.e("CameraFragment", "Permissions denied")
            Toast.makeText(
                requireContext(),
                "Camera permissions are required",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}