package com.example.retailbillingsystem;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DeliveryFragment extends Fragment {

    private DatabaseHelper dbHelper;
    private DeliveryAdapter adapter;

    // Static helper class for item display
    public static class BilledItem {
        public String productName;
        public int quantity;
        public BilledItem(String name, int qty) {
            this.productName = name;
            this.quantity = qty;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_delivery, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        RecyclerView rvDeliveries = view.findViewById(R.id.rvDeliveries);
        rvDeliveries.setLayoutManager(new LinearLayoutManager(getContext()));

        adapter = new DeliveryAdapter();
        rvDeliveries.setAdapter(adapter);
        loadDeliveries();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadDeliveries();
    }

    private void loadDeliveries() {
        if (adapter != null) {
            adapter.setItems(dbHelper.getUndeliveredItems());
        }
    }

    private class DeliveryAdapter extends RecyclerView.Adapter<DeliveryAdapter.ViewHolder> {
        private List<DatabaseHelper.DeliveryItem> items = new ArrayList<>();

        void setItems(List<DatabaseHelper.DeliveryItem> items) {
            this.items = new ArrayList<>(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_delivery_row, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DatabaseHelper.DeliveryItem item = items.get(position);
            holder.tvOrderId.setText("Order: " + item.orderId);
            holder.tvAddress.setText("Address: " + item.address);
            holder.tvMeta.setText(String.format(Locale.US, "Collect Cash: %s | Time: %s", item.toBePaid ? "Yes" : "No", item.deliveryTime));
            
            holder.btnDone.setOnClickListener(v -> {
                dbHelper.markDeliveryCompleted(item.orderId);
                Toast.makeText(getContext(), "Order marked as Delivered", Toast.LENGTH_SHORT).show();
                loadDeliveries();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvOrderId, tvAddress, tvMeta;
            MaterialButton btnDone;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvOrderId = itemView.findViewById(R.id.tvDeliveryOrderId);
                tvAddress = itemView.findViewById(R.id.tvDeliveryAddress);
                tvMeta = itemView.findViewById(R.id.tvDeliveryMeta);
                btnDone = itemView.findViewById(R.id.btnMarkDelivered);
            }
        }
    }
}