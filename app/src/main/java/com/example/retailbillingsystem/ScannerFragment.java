package com.example.retailbillingsystem;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.ArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScannerFragment extends Fragment {

    private static final int PERMISSION_CODE = 1001;
    private static final String ARG_EXISTING_ITEMS = "existing_items";
    private static final String ARG_SINGLE_SCAN = "single_scan";

    private PreviewView previewView;
    private TextView barcodeText;
    private View scanArea;
    private MaterialButton btnBack;
    private MaterialButton btnProceed;
    private DatabaseHelper dbHelper;
    private ExecutorService cameraExecutor;
    private ToneGenerator toneGenerator;
    private final ArrayList<String> scannedBarcodes = new ArrayList<>();
    private String lastScannedValue = "";
    private long lastScanTimestamp = 0;
    private boolean singleScanMode = false;

    public static ScannerFragment newInstance(ArrayList<String> existingItems) {
        ScannerFragment fragment = new ScannerFragment();
        Bundle args = new Bundle();
        args.putStringArrayList(ARG_EXISTING_ITEMS, existingItems);
        args.putBoolean(ARG_SINGLE_SCAN, false);
        fragment.setArguments(args);
        return fragment;
    }

    public static ScannerFragment newSingleScanInstance() {
        ScannerFragment fragment = new ScannerFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_SINGLE_SCAN, true);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            singleScanMode = getArguments().getBoolean(ARG_SINGLE_SCAN, false);
            ArrayList<String> existing = getArguments().getStringArrayList(ARG_EXISTING_ITEMS);
            if (existing != null) {
                scannedBarcodes.addAll(existing);
            }
        }
        if (!singleScanMode) {
            dbHelper = new DatabaseHelper(requireContext());
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_scanner, container, false);
        previewView = view.findViewById(R.id.previewView);
        barcodeText = view.findViewById(R.id.barcodeText);
        scanArea = view.findViewById(R.id.scanArea);
        btnBack = view.findViewById(R.id.btnBack);
        btnProceed = view.findViewById(R.id.btnProceed);

        if (singleScanMode) {
            btnProceed.setText("Use Barcode");
        }

        cameraExecutor = Executors.newSingleThreadExecutor();
        toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);

        btnBack.setOnClickListener(v -> {
            if (singleScanMode && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).onSingleBarcodeScanCancelled();
            }
            if (getParentFragmentManager().getBackStackEntryCount() > 0) {
                getParentFragmentManager().popBackStack();
            } else if (!singleScanMode) {
                getParentFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, new BillingFragment())
                        .commit();
            }
        });

        btnProceed.setOnClickListener(v -> {
            if (singleScanMode) {
                if (lastScannedValue.isEmpty()) {
                    Toast.makeText(getContext(), "No barcode scanned yet", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).onSingleBarcodeScanned(lastScannedValue);
                }
                getParentFragmentManager().popBackStack();
                return;
            }

            if (scannedBarcodes.isEmpty()) {
                Toast.makeText(getContext(), "No items scanned yet", Toast.LENGTH_SHORT).show();
                return;
            }
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, BillingFragment.newInstance(scannedBarcodes))
                    .addToBackStack(null)
                    .commit();
        });

        if (allPermissionsGranted()) {
            startCamera();
        } else {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, PERMISSION_CODE);
        }
        return view;
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext());

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Log.e("Scanner", "Error starting camera", e);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void bindCameraUseCases(@NonNull ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        BarcodeScannerOptions options =
                new BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(
                                Barcode.FORMAT_CODE_128,
                                Barcode.FORMAT_CODE_39,
                                Barcode.FORMAT_CODE_93,
                                Barcode.FORMAT_ITF,
                                Barcode.FORMAT_EAN_13,
                                Barcode.FORMAT_EAN_8,
                                Barcode.FORMAT_UPC_A,
                                Barcode.FORMAT_UPC_E,
                                Barcode.FORMAT_CODABAR)
                        .build();

        BarcodeScanner scanner = BarcodeScanning.getClient(options);

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        imageAnalysis.setAnalyzer(cameraExecutor, image -> {
            long currentTimestamp = System.currentTimeMillis();
            if (currentTimestamp - lastScanTimestamp < 700) {
                image.close();
                return;
            }

            InputImage inputImage = InputImage.fromMediaImage(image.getImage(), image.getImageInfo().getRotationDegrees());
            scanner.process(inputImage)
                    .addOnSuccessListener(barcodes -> {
                        if (barcodes.isEmpty()) {
                            return;
                        }

                        for (Barcode barcode : barcodes) {
                            Rect boundingBox = barcode.getBoundingBox();
                            if (boundingBox != null && isBarcodeInScanArea(boundingBox, image.getWidth(), image.getHeight(), image.getImageInfo().getRotationDegrees())) {
                                String rawValue = barcode.getRawValue();

                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (rawValue != null && !rawValue.isEmpty()) {
                                            boolean validForBilling = singleScanMode || (dbHelper != null && dbHelper.getProductByBarcode(rawValue) != null);
                                            lastScanTimestamp = System.currentTimeMillis();
                                            if (validForBilling) {
                                                if (!rawValue.equals(lastScannedValue)) {
                                                    lastScannedValue = rawValue;
                                                    if (!singleScanMode) {
                                                        scannedBarcodes.add(rawValue);
                                                    }
                                                    toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 150);
                                                }
                                                barcodeText.setText(rawValue);
                                                barcodeText.setTextColor(Color.WHITE);
                                                barcodeText.setBackgroundColor(Color.parseColor("#80000000"));
                                            } else {
                                                lastScannedValue = rawValue;
                                                barcodeText.setText("Item not found in database");
                                                barcodeText.setTextColor(Color.RED);
                                                barcodeText.setBackgroundColor(Color.WHITE);
                                            }
                                        } else {
                                            barcodeText.setText("BARCODE NOT LEGIBLE");
                                            barcodeText.setTextColor(Color.RED);
                                            barcodeText.setBackgroundColor(Color.WHITE);
                                        }
                                    });
                                }
                            }
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                barcodeText.setText("BARCODE NOT LEGIBLE");
                                barcodeText.setTextColor(Color.RED);
                                barcodeText.setBackgroundColor(Color.WHITE);
                            });
                        }
                    })
                    .addOnCompleteListener(task -> image.close());
        });

        CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

        try {
            cameraProvider.unbindAll();
            cameraProvider.bindToLifecycle(getViewLifecycleOwner(), cameraSelector, preview, imageAnalysis);
        } catch (Exception e) {
            Log.e("Scanner", "Use case binding failed", e);
        }
    }

    private boolean isBarcodeInScanArea(Rect barcodeRect, int imageWidth, int imageHeight, int rotation) {
        int[] location = new int[2];
        scanArea.getLocationOnScreen(location);
        Rect viewfinderRect = new Rect(location[0], location[1], location[0] + scanArea.getWidth(), location[1] + scanArea.getHeight());

        int[] previewLocation = new int[2];
        previewView.getLocationOnScreen(previewLocation);
        viewfinderRect.offset(-previewLocation[0], -previewLocation[1]);

        float scaleX;
        float scaleY;
        if (rotation == 90 || rotation == 270) {
            scaleX = (float) previewView.getWidth() / imageHeight;
            scaleY = (float) previewView.getHeight() / imageWidth;
        } else {
            scaleX = (float) previewView.getWidth() / imageWidth;
            scaleY = (float) previewView.getHeight() / imageHeight;
        }

        Rect mappedBarcodeRect = new Rect(
                (int) (barcodeRect.left * scaleX),
                (int) (barcodeRect.top * scaleY),
                (int) (barcodeRect.right * scaleX),
                (int) (barcodeRect.bottom * scaleY)
        );

        return viewfinderRect.contains(mappedBarcodeRect.centerX(), mappedBarcodeRect.centerY());
    }

    private boolean allPermissionsGranted() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_CODE) {
            if (allPermissionsGranted()) {
                startCamera();
            } else {
                Toast.makeText(getContext(), "Camera permission required", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cameraExecutor.shutdown();
        if (toneGenerator != null) {
            toneGenerator.release();
        }
    }
}
