import React, { useState, useEffect } from "react";

import {
  OrderDetailsSection,
  ReturnItemsSection,

  ReturnReceiptDialog,
} from "./components";
import { useDispatch, useSelector } from "react-redux";
import { getOrdersByBranch } from "../../../Redux Toolkit/features/order/orderThunks";
import OrderTable from "./components/OrderTable";
import { useTranslation } from "react-i18next";
import { useLocation } from "react-router";

// Return reasons

const ReturnOrderPage = () => {
  const { t } = useTranslation();
  const [selectedOrder, setSelectedOrder] = useState(null);
  const [showReceiptDialog, setShowReceiptDialog] = useState(false);
  const [refundDetails, setRefundDetails] = useState(null);

  const dispatch = useDispatch();
  const location = useLocation();
  const { branch } = useSelector((state) => state.branch);

  // Fetch orders for the branch on mount or when branch changes
  useEffect(() => {
    console.log("branch ", branch);
    if (branch?.id) {
      dispatch(getOrdersByBranch({ branchId: branch.id, status: "COMPLETED" }));
    }
  }, [dispatch, branch]);

  useEffect(() => {
    if (location.state?.order) {
      setSelectedOrder(location.state.order);
    }
  }, [location.state]);



  const handleSelectOrder = (order) => {
    console.log("selected order", order);
    setRefundDetails(null);
    setSelectedOrder(order);
  };

  return (
    <div className="h-full flex flex-col">
      <div className="p-4 bg-card border-b">
        <h1 className="text-2xl font-bold">{t('dashboard.cashier.return.title')}</h1>
      </div>

      <div className="flex-1 flex overflow-hidden">
        {/* Left Column - Order Search & Selection */}
        {!selectedOrder ? (
          <OrderTable handleSelectOrder={handleSelectOrder} />
        ) : (
          <>
            <OrderDetailsSection
              selectedOrder={selectedOrder}
              setSelectedOrder={setSelectedOrder}
            />
            <ReturnItemsSection
              setShowReceiptDialog={setShowReceiptDialog}
              setRefundDetails={setRefundDetails}
              selectedOrder={selectedOrder}
            />
          </>
        )}
      </div>

      {selectedOrder && (
        <ReturnReceiptDialog
          showReceiptDialog={showReceiptDialog}
          setShowReceiptDialog={setShowReceiptDialog}
          selectedOrder={selectedOrder}
          refundDetails={refundDetails}
        />
      )}
    </div>
  );
};

export default ReturnOrderPage;
