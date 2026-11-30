package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.dto.QuoteDto;
import com.adityansh.tradenest.common.model.Fees;
import com.adityansh.tradenest.common.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** The atomic part of a trade. The account row is locked so double-clicks cannot overspend. */
@Service
public class TradeExecutor {

    private final AccountRepository accounts;
    private final HoldingRepository holdings;
    private final OrderRepository orders;

    public TradeExecutor(AccountRepository accounts, HoldingRepository holdings, OrderRepository orders) {
        this.accounts = accounts;
        this.holdings = holdings;
        this.orders = orders;
    }

    @Transactional
    public TradeOrder execute(Long userId, QuoteDto quote, int qty, TradeOrder.Type type) {
        Account acc = accounts.lockById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Account not found. Please log in again."));

        double price = quote.price();
        double turnover = Fees.round2(price * qty);
        double fee = Fees.brokerage(turnover);

        TradeOrder order = new TradeOrder();
        order.setUserId(userId);
        order.setSymbol(quote.symbol());
        order.setType(type);
        order.setQuantity(qty);
        order.setPrice(price);
        order.setFee(fee);
        order.setCreatedAt(Instant.now());

        if (type == TradeOrder.Type.BUY) {
            double cost = turnover + fee;
            if (acc.getCash() + 1e-9 < cost) {
                throw ApiException.badRequest("Insufficient cash. Needed " + inr(cost) + " including fees, available " + inr(acc.getCash()) + ".");
            }
            acc.setCash(Fees.round2(acc.getCash() - cost));
            Holding h = holdings.findByUserIdAndSymbol(userId, quote.symbol()).orElseGet(() -> {
                Holding n = new Holding();
                n.setUserId(userId);
                n.setSymbol(quote.symbol());
                return n;
            });
            int newQty = h.getQuantity() + qty;
            h.setAveragePrice((h.getAveragePrice() * h.getQuantity() + turnover) / newQty);
            h.setQuantity(newQty);
            holdings.save(h);
        } else {
            Holding h = holdings.findByUserIdAndSymbol(userId, quote.symbol())
                    .orElseThrow(() -> ApiException.badRequest("You do not own any " + quote.symbol() + "."));
            if (h.getQuantity() < qty) {
                throw ApiException.badRequest("You only own " + h.getQuantity() + " shares of " + quote.symbol() + ".");
            }
            order.setRealizedPnl(Fees.round2((price - h.getAveragePrice()) * qty - fee));
            acc.setCash(Fees.round2(acc.getCash() + turnover - fee));
            if (h.getQuantity() == qty) {
                holdings.delete(h);
            } else {
                h.setQuantity(h.getQuantity() - qty);
                holdings.save(h);
            }
        }
        accounts.save(acc);
        return orders.save(order);
    }

    private static String inr(double v) {
        return "Rs " + String.format("%,.2f", v);
    }
}
