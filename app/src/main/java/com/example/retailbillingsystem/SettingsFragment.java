package com.example.retailbillingsystem;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SettingsFragment extends Fragment {

    private DatabaseHelper dbHelper;
    private LinearLayout gstRatesContainer;
    private boolean shouldOpenProductList = false;

    public static SettingsFragment newInstance(boolean openProductList) {
        SettingsFragment fragment = new SettingsFragment();
        Bundle args = new Bundle();
        args.putBoolean("open_product_list", openProductList);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            shouldOpenProductList = getArguments().getBoolean("open_product_list", false);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        MaterialButton btnAddProduct = view.findViewById(R.id.btnAddProductFromSettings);
        MaterialButton btnViewProductList = view.findViewById(R.id.btnViewProductList);
        gstRatesContainer = view.findViewById(R.id.gstRatesContainer);

        loadGstRates(inflater);

        btnAddProduct.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showProductEntryModal((barcode, name, price, gst) -> {
                    try {
                        dbHelper.addOrUpdateProduct(barcode, name, price, gst);
                        Toast.makeText(getContext(), "Product saved", Toast.LENGTH_SHORT).show();
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(getContext(), "Invalid GST slab selected", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        btnViewProductList.setOnClickListener(v -> showProductListDialog());

        if (shouldOpenProductList) {
            shouldOpenProductList = false; // reset
            view.post(this::showProductListDialog);
        }

        return view;
    }

    private void showProductListDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_product_list, null, false);
        RecyclerView rvProducts = dialogView.findViewById(R.id.rvDialogProducts);
        rvProducts.setLayoutManager(new LinearLayoutManager(getContext()));

        List<ProductDatabase.Product> products = dbHelper.getAllProducts();
        ProductManageAdapter adapter = new ProductManageAdapter(products);
        rvProducts.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setNegativeButton("Close", null)
                .create();

        adapter.setListener(new ProductManageAdapter.Listener() {
            @Override
            public void onEdit(ProductDatabase.Product product) {
                dialog.dismiss();
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).showProductEntryModalForEdit(product, (barcode, name, price, gst) -> {
                        try {
                            dbHelper.addOrUpdateProduct(barcode, name, price, gst);
                            Toast.makeText(getContext(), "Product updated", Toast.LENGTH_SHORT).show();
                        } catch (IllegalArgumentException e) {
                            Toast.makeText(getContext(), "Invalid GST slab selected", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }

            @Override
            public void onDelete(ProductDatabase.Product product) {
                dbHelper.deleteProduct(product.barcode);
                Toast.makeText(getContext(), "Product deleted", Toast.LENGTH_SHORT).show();
                adapter.setProducts(dbHelper.getAllProducts());
            }
        });

        dialog.show();
    }

    private void loadGstRates(LayoutInflater inflater) {
        gstRatesContainer.removeAllViews();
        List<DatabaseHelper.GstRate> rates = dbHelper.getGstRates();

        for (DatabaseHelper.GstRate rate : rates) {
            View row = inflater.inflate(R.layout.item_gst_rate_row, gstRatesContainer, false);
            TextView tvSlabName = row.findViewById(R.id.tvGstSlabName);
            TextInputEditText etPercent = row.findViewById(R.id.etGstPercentEdit);
            MaterialButton btnSave = row.findViewById(R.id.btnSaveGstRate);

            tvSlabName.setText(rate.slabName + " (" + rate.slabCode + ")");
            etPercent.setText(formatPercent(rate.percent));

            btnSave.setOnClickListener(v -> {
                String input = etPercent.getText() == null ? "" : etPercent.getText().toString().trim();
                if (input.isEmpty()) {
                    Toast.makeText(getContext(), "Enter GST percent", Toast.LENGTH_SHORT).show();
                    return;
                }

                double newPercent;
                try {
                    newPercent = Double.parseDouble(input);
                } catch (NumberFormatException e) {
                    Toast.makeText(getContext(), "Invalid GST percent", Toast.LENGTH_SHORT).show();
                    return;
                }

                try {
                    dbHelper.updateGstRatePercent(rate.slabCode, newPercent);
                    Toast.makeText(getContext(), "GST updated", Toast.LENGTH_SHORT).show();
                    loadGstRates(inflater);
                } catch (IllegalArgumentException e) {
                    Toast.makeText(getContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });

            gstRatesContainer.addView(row);
        }
    }

    private String formatPercent(double percent) {
        if (Math.floor(percent) == percent) {
            return String.format(Locale.US, "%.0f", percent);
        }
        return String.format(Locale.US, "%.2f", percent);
    }

    private static class ProductManageAdapter extends RecyclerView.Adapter<ProductManageAdapter.ViewHolder> {
        interface Listener {
            void onEdit(ProductDatabase.Product product);
            void onDelete(ProductDatabase.Product product);
        }

        private List<ProductDatabase.Product> products;
        private Listener listener;

        ProductManageAdapter(List<ProductDatabase.Product> products) {
            this.products = new ArrayList<>(products);
        }

        void setListener(Listener listener) {
            this.listener = listener;
        }

        void setProducts(List<ProductDatabase.Product> products) {
            this.products = new ArrayList<>(products);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product_manage_row, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ProductDatabase.Product product = products.get(position);
            holder.tvName.setText(product.name);
            holder.tvMeta.setText(String.format("Barcode: %s | Price: \u20B9%.2f | GST: %.2f%%", product.barcode, product.price, product.gstPercent));
            holder.btnEdit.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onEdit(product);
                }
            });
            holder.btnDelete.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDelete(product);
                }
            });
        }

        @Override
        public int getItemCount() {
            return products.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName;
            TextView tvMeta;
            MaterialButton btnEdit;
            MaterialButton btnDelete;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvManageProductName);
                tvMeta = itemView.findViewById(R.id.tvManageProductMeta);
                btnEdit = itemView.findViewById(R.id.btnEditProduct);
                btnDelete = itemView.findViewById(R.id.btnDeleteProduct);
            }
        }
    }
}