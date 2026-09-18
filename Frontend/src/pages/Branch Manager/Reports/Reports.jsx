import React from "react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { FileText, BarChart2, Users, Package, Download } from "lucide-react";
import jsPDF from "jspdf";
import { useTranslation } from "react-i18next";
import { useDispatch, useSelector } from "react-redux";
import { useEffect } from "react";
import { getDailySalesChart, getPaymentBreakdown, getTodayOverview } from "@/Redux Toolkit/features/branchAnalytics/branchAnalyticsThunks";
import { getInventoryByBranch } from "@/Redux Toolkit/features/inventory/inventoryThunks";
import { getOrdersByBranch } from "@/Redux Toolkit/features/order/orderThunks";
import { findBranchEmployees } from "@/Redux Toolkit/features/employee/employeeThunks";

export default function Reports() {
  const { t } = useTranslation();
  const dispatch = useDispatch();
  const branch = useSelector((state) => state.branch.branch);
  const { dailySales, paymentBreakdown, todayOverview } = useSelector((state) => state.branchAnalytics);
  const inventories = useSelector((state) => state.inventory.inventories || []);
  const orders = useSelector((state) => state.order.orders || []);
  const employees = useSelector((state) => state.employee.employees || []);

  useEffect(() => {
    if (!branch?.id) return;
    const today = new Date().toISOString().slice(0, 10);
    dispatch(getDailySalesChart({ branchId: branch.id, days: 7 }));
    dispatch(getPaymentBreakdown({ branchId: branch.id, date: today }));
    dispatch(getTodayOverview(branch.id));
    dispatch(getInventoryByBranch(branch.id));
    dispatch(getOrdersByBranch({ branchId: branch.id }));
    dispatch(findBranchEmployees({ branchId: branch.id }));
  }, [branch?.id, dispatch]);

  const reportTypes = [
    {
      id: "sales",
      title: t('dashboard.branchManager.reports.types.sales.title'),
      description: t('dashboard.branchManager.reports.types.sales.desc'),
      icon: <BarChart2 className="w-6 h-6 text-emerald-400" />,
    },
    {
      id: "inventory",
      title: t('dashboard.branchManager.reports.types.inventory.title'),
      description: t('dashboard.branchManager.reports.types.inventory.desc'),
      icon: <Package className="w-6 h-6 text-emerald-400" />,
    },
    {
      id: "customer",
      title: t('dashboard.branchManager.reports.types.customer.title'),
      description: t('dashboard.branchManager.reports.types.customer.desc'),
      icon: <Users className="w-6 h-6 text-emerald-400" />,
    },
    {
      id: "employee",
      title: t('dashboard.branchManager.reports.types.employee.title'),
      description: t('dashboard.branchManager.reports.types.employee.desc'),
      icon: <FileText className="w-6 h-6 text-emerald-400" />,
    },
    {
      id: "transaction",
      title: t('dashboard.branchManager.reports.types.transaction.title'),
      description: t('dashboard.branchManager.reports.types.transaction.desc'),
      icon: <FileText className="w-6 h-6 text-emerald-400" />,
    },
    {
      id: "tax",
      title: t('dashboard.branchManager.reports.types.tax.title'),
      description: t('dashboard.branchManager.reports.types.tax.desc'),
      icon: <FileText className="w-6 h-6 text-emerald-400" />,
    },
  ];

  const handleGenerateReport = (report) => {
    const doc = new jsPDF();
    doc.setFontSize(22);
    doc.text(`${report.title}`, 105, 20, null, null, "center");

    doc.setFontSize(12);
    doc.text(`Branch: ${branch?.name || "-"}`, 15, 32);
    doc.text(`Generated: ${new Date().toLocaleString()}`, 15, 39);

    const lines = [];
    const money = (value) => new Intl.NumberFormat("vi-VN", {
      style: "currency",
      currency: "VND",
    }).format(Number(value || 0));

    if (report.id === "sales") {
      lines.push(`Today sales: ${money(todayOverview?.totalSales)}`);
      lines.push(`Orders today: ${todayOverview?.ordersToday ?? 0}`);
      lines.push("Last 7 days:");
      dailySales.forEach((item) => lines.push(`${item.date}: ${money(item.totalSales)}`));
      lines.push("Payment breakdown:");
      paymentBreakdown.forEach((item) => lines.push(`${item.type}: ${money(item.totalAmount)} (${item.transactionCount})`));
    } else if (report.id === "inventory") {
      lines.push(`Inventory items: ${inventories.length}`);
      lines.push(`Total units: ${inventories.reduce((sum, item) => sum + Number(item.quantity || 0), 0)}`);
      inventories.forEach((item) => lines.push(`Product ${item.productId}: ${item.quantity} units`));
    } else if (report.id === "employee") {
      lines.push(`Employees: ${employees.length}`);
      employees.forEach((employee) => lines.push(`${employee.fullName} - ${employee.role}`));
    } else if (report.id === "customer") {
      const customers = new Map();
      orders.forEach((order) => {
        if (order.customer?.id) customers.set(order.customer.id, order.customer.fullName || order.customer.email || "Customer");
      });
      lines.push(`Customers in branch orders: ${customers.size}`);
      [...customers.values()].forEach((name) => lines.push(name));
    } else if (report.id === "transaction") {
      lines.push(`Transactions: ${orders.length}`);
      orders.forEach((order) => lines.push(`#ORD-${order.id}: ${money(order.totalAmount)} - ${order.status || "-"}`));
    } else if (report.id === "tax") {
      const gross = orders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0);
      lines.push(`Gross sales (VAT included): ${money(gross)}`);
      lines.push(`Estimated VAT 10%: ${money(gross * 10 / 110)}`);
      lines.push("VAT is calculated from order totals using the configured 10% rate.");
    }

    let y = 50;
    lines.slice(0, 45).forEach((line) => {
      doc.text(String(line).slice(0, 110), 15, y);
      y += 7;
    });

    doc.save(`${report.title.replace(/ /g, "_")}.pdf`);
  };

  return (
    <div className="space-y-6 text-white">
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <h2 className="text-3xl font-bold tracking-tight text-white">{t('dashboard.branchManager.reports.title')}</h2>
          <p className="text-gray-400 mt-1">
            {t('dashboard.branchManager.reports.subtitle')}
          </p>
        </div>
      </div>

      <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
        {reportTypes.map((report, index) => (
          <Card key={index} className="bg-black/20 backdrop-blur-lg border border-white/10 text-white flex flex-col">
            <CardHeader className="flex flex-row items-center gap-4 space-y-0">
              <div className="p-3 bg-emerald-500/10 rounded-lg">
                {report.icon}
              </div>
              <CardTitle className="text-lg font-semibold text-white">{report.title}</CardTitle>
            </CardHeader>
            <CardContent className="flex-1">
              <p className="text-sm text-gray-400">{report.description}</p>
            </CardContent>
            <div className="p-6 pt-0">
              <Button
                variant="outline"
                className="w-full bg-transparent border-white/20 text-gray-300 hover:bg-white/10 hover:text-white"
                onClick={() => handleGenerateReport(report)}
              >
                <Download className="w-4 h-4 mr-2" />
                {t('dashboard.branchManager.reports.generate')}
              </Button>
            </div>
          </Card>
        ))}
      </div>
    </div>
  );
}
