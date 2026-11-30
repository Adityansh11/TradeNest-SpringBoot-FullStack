package com.adityansh.tradenest.market;

import java.util.List;

/** Illustrative starting prices (fictional snapshot, not live data). */
public final class SeedData {

    private SeedData() {
    }

    public static List<Stock> stocks() {
        return List.of(
                new Stock("RELIANCE", "Reliance Industries", 2940.20, "Energy"),
                new Stock("ONGC", "Oil & Natural Gas Corp", 268.30, "Energy"),
                new Stock("TCS", "Tata Consultancy Services", 4125.60, "IT"),
                new Stock("INFY", "Infosys", 1788.35, "IT"),
                new Stock("WIPRO", "Wipro", 305.40, "IT"),
                new Stock("HDFCBANK", "HDFC Bank", 1742.10, "Banking"),
                new Stock("ICICIBANK", "ICICI Bank", 1388.25, "Banking"),
                new Stock("KOTAKBANK", "Kotak Mahindra Bank", 1786.90, "Banking"),
                new Stock("SBIN", "State Bank of India", 964.50, "Banking"),
                new Stock("BAJFINANCE", "Bajaj Finance", 7120.40, "Financials"),
                new Stock("ITC", "ITC Limited", 521.40, "FMCG"),
                new Stock("HINDUNILVR", "Hindustan Unilever", 2398.15, "FMCG"),
                new Stock("TATAMOTORS", "Tata Motors", 812.75, "Automobile"),
                new Stock("MARUTI", "Maruti Suzuki", 12450.00, "Automobile"),
                new Stock("SUNPHARMA", "Sun Pharmaceutical", 1682.35, "Pharma"),
                new Stock("DRREDDY", "Dr. Reddy's Laboratories", 1262.80, "Pharma"),
                new Stock("LT", "Larsen & Toubro", 3585.60, "Infrastructure"),
                new Stock("BHARTIARTL", "Bharti Airtel", 1624.75, "Telecom")
        );
    }
}
