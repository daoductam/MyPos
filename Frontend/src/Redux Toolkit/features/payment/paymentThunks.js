import { createAsyncThunk } from "@reduxjs/toolkit";
import api, { getAccessToken } from "../../../utils/api";

const getPaymentErrorMessage = (error, fallback) => {
  const responseData = error.response?.data;
  if (typeof responseData === "string") return responseData;
  return responseData?.message || error.message || fallback;
};

export const createPaymentLinkThunk = createAsyncThunk(
  "payment/createPaymentLink",
  async ({ planId, paymentMethod }, { rejectWithValue }) => {
    try {
      const response = await api.post(
        `/api/v1/payments/create?planId=${planId}&paymentMethod=${paymentMethod}`,{},
        {
          headers: {
            Authorization: `Bearer ${getAccessToken()}`,
          },
        }
      );

      if (response.data?.payment_link_url) {
        window.open(response.data.payment_link_url, "_blank");
      }
      console.log("Payment link created:", response.data);
      return response.data;
    } catch (error) {
      console.log("Error creating payment link:", error);
      return rejectWithValue(
        getPaymentErrorMessage(error, "Không thể tạo liên kết thanh toán")
      );
    }
  }
);

export const proceedPaymentThunk = createAsyncThunk(
  "payment/proceedPayment",
  async ({ paymentId, paymentLinkId }, { rejectWithValue }) => {
    try {
      const response = await api.patch(
        `/api/v1/payments/proceed?paymentId=${paymentId}&paymentLinkId=${paymentLinkId}`
      );
      return response.data;
    } catch (error) {
      return rejectWithValue(
        getPaymentErrorMessage(error, "Không thể xác nhận thanh toán")
      );
    }
  }
);
