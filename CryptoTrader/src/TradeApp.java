import java.io.*;
import java.util.*;
import java.util.stream.*;

// ================== MAIN CLASS ==================
public class TradeApp {

    // ================== ABSTRACT ASSET ==================
    static abstract class Asset {
        String symbol;
        Asset(String symbol) {
            this.symbol = symbol;
        }
    }

    // ================== CRYPTO ==================
    static class Crypto extends Asset {
        Crypto(String symbol) {
            super(symbol);
        }
    }

    // ================== TRADE ==================
    static class Trade {
        String symbol;
        double qty;
        double price;
        String side; // BUY / SELL

        Trade(String symbol, double qty, double price, String side) {
            this.symbol = symbol;
            this.qty = qty;
            this.price = price;
            this.side = side;
        }
    }

    // ================== EXCEPTIONS ==================
    static class InvalidTradeException extends Exception {
        InvalidTradeException(String msg) {
            super(msg);
        }
    }

    static class SymbolNotFoundException extends Exception {
        SymbolNotFoundException(String msg) {
            super(msg);
        }
    }

    // ================== STRATEGY (INTERFACE) ==================
    interface ValuationService {
        double calculatePNL(double qty, double buyPrice, double marketPrice);
    }

    // ================== STRATEGY IMPLEMENTATION ==================
    static class SimpleValuation implements ValuationService {
        public double calculatePNL(double qty, double buy, double market) {
            return qty * (market - buy);
        }
    }

    // ================== OBSERVER ==================
    interface PriceObserver {
        void alert(String msg);
    }

    static class ConsoleAlert implements PriceObserver {
        public void alert(String msg) {
            try (FileWriter fw = new FileWriter("alerts.txt", true)) {
                fw.write(msg + "\n");
            } catch (Exception ignored) {}
            System.out.println("ALERT: " + msg);
        }
    }

    // ================== STORAGE ==================
    static Map<String, List<Trade>> tradeMap = new HashMap<>();
    static Map<String, Double> prices = new HashMap<>();

    static ValuationService valuation = new SimpleValuation();
    static PriceObserver observer = new ConsoleAlert();

    // ================== LOAD PRICES CSV ==================
    static void loadPrices() {
        prices.clear();
        try (BufferedReader br = new BufferedReader(new FileReader("prices.csv"))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] a = line.split(",");
                if (a.length != 2) continue;
                prices.put(a[0].trim(), Double.parseDouble(a[1].trim()));
            }
        } catch (Exception e) {
            System.out.println("ERROR loading prices.csv");
        }
    }

    // ================== LOAD TRADES CSV ==================
    static void loadTrades() {
        tradeMap.clear();
        try (BufferedReader br = new BufferedReader(new FileReader("trades.csv"))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] a = line.split(",");
                if (a.length != 4) continue;

                String symbol = a[0].trim();
                double qty = Double.parseDouble(a[1].trim());
                double price = Double.parseDouble(a[2].trim());
                String side = a[3].trim();

                tradeMap
                    .computeIfAbsent(symbol, k -> new ArrayList<>())
                    .add(new Trade(symbol, qty, price, side));
            }
        } catch (Exception e) {
            System.out.println("ERROR loading trades.csv");
        }
    }

    // ================== ADD TRADE ==================
    static void addTrade(Scanner sc) throws InvalidTradeException {
        System.out.print("Symbol: ");
        String s = sc.next();
        System.out.print("Qty: ");
        double q = sc.nextDouble();
        System.out.print("Price: ");
        double p = sc.nextDouble();
        System.out.print("BUY/SELL: ");
        String side = sc.next();

        if (!side.equalsIgnoreCase("BUY") && !side.equalsIgnoreCase("SELL"))
            throw new InvalidTradeException("Invalid side");

        try (FileWriter fw = new FileWriter("trades.csv", true)) {
            fw.write(s + "," + q + "," + p + "," + side.toUpperCase() + "\n");
        } catch (IOException e) {}

        loadTrades();
    }

    // ================== SHOW HOLDINGS ==================
    static void showHoldings() throws SymbolNotFoundException {
        loadPrices();
        for (String symbol : tradeMap.keySet()) {
            if (!prices.containsKey(symbol))
                throw new SymbolNotFoundException("Price missing for " + symbol);

            List<Trade> trades = tradeMap.get(symbol);

            double totalQty = trades.stream()
                    .filter(t -> t.side.equals("BUY"))
                    .mapToDouble(t -> t.qty).sum();

            double avgBuy = trades.stream()
                    .filter(t -> t.side.equals("BUY"))
                    .mapToDouble(t -> t.qty * t.price)
                    .sum() / totalQty;

            double market = prices.get(symbol);
            double pnl = valuation.calculatePNL(totalQty, avgBuy, market);
            double pct = (pnl / (totalQty * avgBuy)) * 100;

            System.out.printf(
                "%s | Qty: %.2f | Avg: %.2f | Market: %.2f | P&L: %.2f (%.2f%%)%n",
                symbol, totalQty, avgBuy, market, pnl, pct
            );

            if (pct > 20)
                observer.alert(symbol + " profit crossed 20%");
        }
    }

    // ================== EXPORT ==================
    static void exportReport() {
        loadPrices();
        try (PrintWriter pw = new PrintWriter("pnl_report.csv")) {
            pw.println("Symbol,Qty,AvgBuy,Market,PNL");
            for (String symbol : tradeMap.keySet()) {
                List<Trade> t = tradeMap.get(symbol);
                double qty = t.stream().mapToDouble(x -> x.qty).sum();
                double avg = t.stream().mapToDouble(x -> x.qty * x.price).sum() / qty;
                double pnl = valuation.calculatePNL(qty, avg, prices.get(symbol));
                pw.println(symbol + "," + qty + "," + avg + "," + prices.get(symbol) + "," + pnl);
            }
        } catch (Exception e) {}
        System.out.println("Report exported.");
    }

    // ================== MENU ==================
    public static void main(String[] args) {
        loadTrades();
        loadPrices();
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.println("\n==== CRYPTO PORTFOLIO MENU ====");
            System.out.println("1. Add Trade");
            System.out.println("2. Show Holdings");
            System.out.println("3. Export Report");
            System.out.println("4. Exit");
            System.out.print("Choice: ");

            try {
                int ch = sc.nextInt();
                switch (ch) {
                    case 1 -> addTrade(sc);
                    case 2 -> showHoldings();
                    case 3 -> exportReport();
                    case 4 -> System.exit(0);
                }
            } catch (Exception e) {
                System.out.println("ERROR: " + e.getMessage());
                sc.nextLine(); // clear buffer
            }
        }
    }
}
