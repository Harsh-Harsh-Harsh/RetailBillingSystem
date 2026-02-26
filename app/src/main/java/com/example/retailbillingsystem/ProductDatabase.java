package com.example.retailbillingsystem;

public class ProductDatabase {

    public static class Product {
        public String barcode;
        public String name;
        public double price;
        public double gstPercent;

        public Product(String barcode, String name, double price, double gstPercent) {
            this.barcode = barcode;
            this.name = name;
            this.price = price;
            this.gstPercent = gstPercent;
        }
    }
}
