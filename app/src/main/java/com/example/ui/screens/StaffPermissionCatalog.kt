package com.example.ui.screens

enum class PermissionRiskBadge(val label: String) {
    NONE(""),
    SENSITIVE("SENSITIVE"),
    DANGER("DANGER"),
    APPROVAL("APPROVAL")
}

data class StaffPermissionItem(
    val id: String,
    val moduleKey: String,
    val title: String,
    val description: String,
    val searchKeywords: String,
    val risk: PermissionRiskBadge = PermissionRiskBadge.NONE,
    val defaultChecked: Boolean = false
)

data class StaffPermissionModule(
    val index: Int,
    val key: String,
    val title: String,
    val subtitle: String,
    val items: List<StaffPermissionItem>
)

data class StaffRolePreset(
    val key: String,
    val title: String,
    val staffRoleLabel: String,
    val badge: String,
    val description: String,
    val moduleSummary: String,
    val scopeNote: String,
    val clearanceDescription: String,
    val targetCount: Int,
    val isDangerNote: Boolean = false,
    val isRecommendedNote: Boolean = false,
    val isCustom: Boolean = false
)

data class FirmBranchOption(
    val id: String,
    val name: String,
    val shortBranchName: String,
    val gstin: String,
    val subtitle: String,
    val isLocked: Boolean = false,
    val defaultAuthorized: Boolean = false
)

object StaffPermissionCatalog {

    const val TOTAL_PERMISSIONS = 96

    val terminalRestrictionOptions: List<String> = listOf(
        "Any Registered Staff Device",
        "Designated POS Terminal Only (Kolkata #01)",
        "Biometric / FIDO2 Hard-Token Required",
        "Restricted to Specific Office Static IP"
    )

    val rolePresets: List<StaffRolePreset> = listOf(
        StaffRolePreset(
            key = "admin",
            title = "System Administrator",
            staffRoleLabel = "Admin",
            badge = "ROOT ADMIN",
            description = "Full unrestricted control across all ledger books, GST filings, and system parameters.",
            moduleSummary = "96 / 96 Modules",
            scopeNote = "Unrestricted Master",
            clearanceDescription = "Root Full Access",
            targetCount = 96,
            isDangerNote = true
        ),
        StaffRolePreset(
            key = "manager",
            title = "Branch / Store Manager",
            staffRoleLabel = "Manager",
            badge = "MANAGER",
            description = "Multi-branch operations, staff supervision, purchase approvals, and inventory adjustments.",
            moduleSummary = "64 / 96 Modules",
            scopeNote = "Operational Control",
            clearanceDescription = "Branch Operations Scope",
            targetCount = 64
        ),
        StaffRolePreset(
            key = "billing",
            title = "Billing & Cashier Operator",
            staffRoleLabel = "Billing Ops",
            badge = "BILLING",
            description = "Quick B2B/B2C POS invoicing, cash payment receipts, thermal prints, and day-end summaries.",
            moduleSummary = "28 / 96 Modules",
            scopeNote = "Recommended for Front-Desk",
            clearanceDescription = "Front-Desk Billing Scope",
            targetCount = 28,
            isRecommendedNote = true
        ),
        StaffRolePreset(
            key = "sales",
            title = "Sales Agent / Field Executive",
            staffRoleLabel = "Sales Exec",
            badge = "SALES",
            description = "Estimates, sales quotations, lead CRM, customer ledger sharing, and field order creation.",
            moduleSummary = "18 / 96 Modules",
            scopeNote = "Mobile Sales Scope",
            clearanceDescription = "Outward Sales Field Scope",
            targetCount = 18
        ),
        StaffRolePreset(
            key = "inventory",
            title = "Purchase & Inventory Keeper",
            staffRoleLabel = "Inventory Mgr",
            badge = "INVENTORY",
            description = "GRN goods inward, stock transfers, barcode tag printing, and physical count reconciliations.",
            moduleSummary = "22 / 96 Modules",
            scopeNote = "Store & Godown Access",
            clearanceDescription = "Stock & Warehousing Scope",
            targetCount = 22
        ),
        StaffRolePreset(
            key = "custom",
            title = "Custom Tailored Role",
            staffRoleLabel = "Custom Role",
            badge = "CUSTOM",
            description = "Start from scratch or tailor exact micro-privileges directly in the Step 3 permission editor.",
            moduleSummary = "Granular Manual Mode",
            scopeNote = "Full Flex",
            clearanceDescription = "Custom User-Defined Scope",
            targetCount = 34,
            isCustom = true
        )
    )

    fun firmBranches(primaryCompanyName: String, primaryGstin: String): List<FirmBranchOption> {
        val baseName = primaryCompanyName.ifBlank { "BLUEBIRD ENTERPRISE" }
        val gst = primaryGstin.ifBlank { "19CLPPS1304M2ZE" }
        return listOf(
            FirmBranchOption(
                id = "branch_ho",
                name = "$baseName (Head Office)",
                shortBranchName = "Head Office (Main)",
                gstin = gst,
                subtitle = "Primary Firm",
                isLocked = true,
                defaultAuthorized = true
            ),
            FirmBranchOption(
                id = "branch_siliguri",
                name = "BLUEBIRD SILIGURI LOGISTICS HUB",
                shortBranchName = "Siliguri Terminal",
                gstin = "19ABCCU9603R1ZM",
                subtitle = "Branch Depot",
                isLocked = false,
                defaultAuthorized = true
            ),
            FirmBranchOption(
                id = "branch_durgapur",
                name = "BLUEBIRD DURGAPUR WHOLESALE",
                shortBranchName = "Durgapur Depot",
                gstin = "19AADCB4412P1ZN",
                subtitle = "Retail Outlet",
                isLocked = false,
                defaultAuthorized = true
            ),
            FirmBranchOption(
                id = "branch_kolkata",
                name = "BLUEBIRD KOLKATA RETAIL DEPOT",
                shortBranchName = "Kolkata Central Hub",
                gstin = "19XYZAB9876C1Z3",
                subtitle = "Central Depot",
                isLocked = false,
                defaultAuthorized = false
            )
        )
    }

    val modules: List<StaffPermissionModule> = listOf(
        // Module 1: Sales & Invoicing (19)
        StaffPermissionModule(
            index = 1,
            key = "sales",
            title = "Sales & Invoicing Module",
            subtitle = "Tax invoices, POS billing & challans",
            items = listOf(
                StaffPermissionItem("s01", "sales", "Create Tax Invoice & Retail Bill", "Generate standard GST compliant tax invoices & cash receipts", "create tax invoice sales bill b2b b2c", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s02", "sales", "Edit Invoices within 24h of Creation", "Allow line-item modifications before daily freeze", "edit invoice 24h revision", PermissionRiskBadge.SENSITIVE, true),
                StaffPermissionItem("s03", "sales", "Void / Cancel Approved Sales Invoice", "Revokes invoice number and generates IRN cancellation API", "void cancel invoice e-way bill", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("s04", "sales", "Apply Manual Trade Discount (up to 15%)", "Counter discount entry on invoice line items", "manual trade discount override", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s05", "sales", "Override Minimum Floor Price (Below Cost)", "Bypass minimum margin enforcement block", "override minimum floor price", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("s06", "sales", "Issue Credit Note (Sales Return)", "Create GST credit notes against past taxable invoices", "issue credit note sales return", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s07", "sales", "View Real-Time Sales Profit Margin", "Shows gross markup margin during cashier checkout", "view sales margin cogs live", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("s08", "sales", "Approve Invoices Exceeding ₹1,00,000", "Sign off high threshold transactions without escalation", "approve high-value invoice limit", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("s09", "sales", "Generate & Push E-Way Bills (Part A & B)", "Direct API submission to NIC E-Way Bill Portal", "generate e-way bill nic portal", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s10", "sales", "Bulk Export Invoices to Excel & CSV", "Mass download of entire financial sales registers", "bulk invoice excel json export", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("s11", "sales", "View Party Outstanding Balances", "Check credit health & overdue receivables", "view customer statement party ledger", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s12", "sales", "Manage Custom Customer Price Lists", "Configure wholesale tier rates for selective buyers", "manage customer price lists tier rates", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("s13", "sales", "Access Recurring Subscription Bills", "Schedule auto-dispatched retainers", "access recurring automated invoices", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("s14", "sales", "Download Tax Invoices as Signed PDFs", "Export digitally signed invoices for external clients", "download pdf tax slips invoices", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s15", "sales", "Print Thermal Cashier Receipts (2/3 Inch)", "Trigger direct ESC/POS hardware printers", "print thermal receipt pos bluetooth", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s16", "sales", "Send WhatsApp Dynamic UPI Payment Links", "Auto-dispatch payment requests with BharatQR", "send whatsapp upi payment link", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s17", "sales", "Issue Delivery Challan (Outward Jobwork)", "Dispatches goods not intended for immediate sale", "manage delivery challans transport outward", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("s18", "sales", "Export Detailed Sales Sub-Ledger", "Comprehensive transaction audit journal", "export full sales ledger book", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("s19", "sales", "Reverse Post-Filing Invoices", "Reopen invoices already reported in provisional GST", "reverse invoice approval manager lock", PermissionRiskBadge.DANGER, false)
            )
        ),
        // Module 2: Purchase & Expense (12)
        StaffPermissionModule(
            index = 2,
            key = "purch",
            title = "Purchase & Expense Module",
            subtitle = "Vendor bills, Debit notes & ITC vouchers",
            items = listOf(
                StaffPermissionItem("p01", "purch", "Record Inward Purchase Bill", "Log supplier tax bills & update accounts payable", "record purchase bill inwards", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("p02", "purch", "Edit Unlocked Purchase Vouchers", "Correct quantities, HSN codes or tax slabs", "edit purchase voucher entry", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("p03", "purch", "Issue Supplier Debit Note", "Log returns to suppliers for input credit reversal", "debit note creation supplier purchase return", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("p04", "purch", "Disburse Vendor Payment-Out (up to ₹25,000)", "Record cash / bank transfers to registered vendors", "vendor payment-out bank payout", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("p05", "purch", "Book Operational Expenses (Petty Cash)", "Fuel, logistics, printing and office supplies", "expense booking office petty cash", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("p06", "purch", "Modify Vendor Credit Days & Limits", "Reconfigure payment grace cycles", "vendor credit limits terms", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("p07", "purch", "Bulk Inward Purchase Import", "Import multi-vendor invoices via CSV/Excel", "bulk purchase bill import excel", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("p08", "purch", "Authorize Purchase Orders > ₹50,000", "Required sign-off before vendor dispatch", "approve high-value purchase order po", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("p09", "purch", "View Inward Landed Costs & COGS", "Confidential procurement cost structures", "view cogs purchase price landed cost", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("p10", "purch", "Audit Full Vendor Statement History", "Full debit/credit chronology of supplier accounts", "vendor statement ledger audit", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("p11", "purch", "Cross-Border Forex Remittance Booking", "Overseas import BOE & customs duty entry", "outward remittance forex purchase import", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("p12", "purch", "Auto-Match GSTR-2B Input Tax Credit", "Reconcile ERP bills against official GST portal 2B data", "gstr-2b itc automatic matching reconciliation", PermissionRiskBadge.SENSITIVE, false)
            )
        ),
        // Module 3: Inventory & Item Master (13)
        StaffPermissionModule(
            index = 3,
            key = "inv",
            title = "Inventory & Item Master",
            subtitle = "Stock counts, barcodes, HSN & transfers",
            items = listOf(
                StaffPermissionItem("i01", "inv", "Create New SKU / Product Card", "Define new inventory article, units and descriptions", "add new sku item master barcode", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("i02", "inv", "Modify Selling MRP & Wholesale Pricing", "Update default catalog prices across cash registers", "modify selling price mrp wholesale", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("i03", "inv", "Physical Stock Audit & Count Adjustments", "Write-off breakage or post surplus physical counts", "physical stock adjustment write-off", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("i04", "inv", "Serial & IMEI Number Management", "Scan & track individual warranty serial codes", "serial imei tracking number", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("i05", "inv", "Barcode / QR Sticker Label Printing", "Generate adhesive price & EAN-13 tags", "barcode printing label generator", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("i06", "inv", "HSN / SAC Tax Slab Reclassification", "Switch item GST rates (e.g. 18% to 12%)", "hsn sac code tax reclassification", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("i07", "inv", "Configure Reorder & Low Stock Alerts", "Set min/max threshold triggers per godown", "low stock threshold alert config", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("i08", "inv", "Batch Expiry Date Overrides", "Force sell near-expiry or expired inventory", "batch expiry date override fmcg", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("i09", "inv", "Initiate Inter-Branch Stock Transfer", "Dispatch transfer notes to sister branch warehouses", "stock transfer between hubs branches", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("i10", "inv", "Allow Negative Inventory Checkout", "Bill items when physical count shows zero", "negative inventory override billing", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("i11", "inv", "Warehouse Rack & Godown Mapping", "Organize bin shelves for rapid picking", "warehouse godown bin mapping location", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("i12", "inv", "Archive / Deactivate SKU Item", "Hide obsolete products from billing terminals", "deactivate delete item master sku", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("i13", "inv", "Bulk Excel Catalog Import", "Batch upload thousands of products via spreadsheet", "bulk excel item import catalog", PermissionRiskBadge.NONE, false)
            )
        ),
        // Module 4: Parties & CRM Directory (12)
        StaffPermissionModule(
            index = 4,
            key = "crm",
            title = "Parties & CRM Directory",
            subtitle = "Customer/vendor profiles, ledgers & limits",
            items = listOf(
                StaffPermissionItem("c01", "crm", "Add New Customer or Vendor Profile", "Register parties with legal name & GSTIN validation", "add new customer vendor client", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("c02", "crm", "Edit Party Contact & Dispatch Address", "Update billing addresses and phone numbers", "edit party contact phone email address", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("c03", "crm", "Modify Party Credit Limits & Overdue Terms", "Adjust maximum receivable exposures", "modify credit limit days terms risk", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("c04", "crm", "View Complete Party Financial Ledger", "Inspect historic debit/credit and bill reconciliations", "access full party ledger balance statement", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("c05", "crm", "Deactivate / Blacklist Counterparty", "Block party from raising new sales or purchases", "deactivate archive party customer vendor", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("c06", "crm", "Export CRM Customer Directory", "Download customer contact database to Excel", "export customer directory contact list phone", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("c07", "crm", "Enforce Credit Hold on Overdue Accounts", "Prevent dispatches until pending dues are resolved", "credit hold enforce stop supply", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("c08", "crm", "Override Consignee Destination Address", "Ship to third-party delivery job sites", "consignee shipping address override", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("c09", "crm", "Manage Customer Loyalty & Trade Tiers", "Assign Bronze, Silver, Gold wholesale badges", "manage customer loyalty tiers gold silver", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("c10", "crm", "Merge Duplicate Party Accounts", "Consolidate multiple ledgers into one master ID", "merge duplicate party accounts reconcile", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("c11", "crm", "Share Statement via WhatsApp / Email", "Direct 1-click dispatch of balance reminder PDFs", "share ledger statement whatsapp pdf link", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("c12", "crm", "Import Parties via Spreadsheet (CSV)", "Batch upload external phonebooks & vendor lists", "import parties spreadsheet bulk csv", PermissionRiskBadge.NONE, false)
            )
        ),
        // Module 5: GST & Taxation Reports (13)
        StaffPermissionModule(
            index = 5,
            key = "gst",
            title = "GST & Taxation Reports",
            subtitle = "GSTR-1, 3B, ITC reconciliation & audit",
            items = listOf(
                StaffPermissionItem("g01", "gst", "View GSTR-1 Outward Return Summary", "Review monthly B2B, B2C, and nil-rated summaries", "view gstr-1 outward taxable return summary", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("g02", "gst", "Download GSTR-3B Computation Sheet", "View net payable tax balance after ITC offset", "download gstr-3b monthly computation return", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("g03", "gst", "Live 2B ITC Discrepancy Reconciliation", "Identify non-filing vendors and mismatched amounts", "reconcile gstr-2b itc matching portal", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("g04", "gst", "Export Offline JSON for GSTN Portal", "Generate government-ready filing schema packages", "export json return nic gstn direct filing", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("g05", "gst", "View Electronic Cash & Credit Ledgers", "Official portal balance breakdown (IGST/CGST/SGST)", "view tax liability ledger electronic cash balance", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("g06", "gst", "Edit Global Tax Rates & Cess Definitions", "Configure 0%, 5%, 12%, 18%, 28% and compensation cess", "edit tax slabs configure rates", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("g07", "gst", "Access Regulatory Statutory Audit Trail", "Complete Section 35(1) immutable verification trail", "audit trail register sec 35 compliance", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("g08", "gst", "Generate HSN Chapter-Wise Summary", "Total quantity and taxable valuation per HSN digit", "generate hsn summary report chapter wise", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("g09", "gst", "SAC Service Tax Audit Reports", "Service accounting codes and freight audit lists", "sac service tax accounting code audit", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("g10", "gst", "Reverse Charge (RCM) Liability Register", "Audit self-invoicing for unregistered GTA and legal fees", "reverse charge mechanism rcm register", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("g11", "gst", "GST Rate Variance Internal Audit", "Flag transactions with potential tariff miscalculations", "gst rate variance audit cross check", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("g12", "gst", "E-Invoice IRP QR Code Generation", "Live API calls to generate government signed B2B QR", "e-invoice irn qr code generation einvoice", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("g13", "gst", "Lock & Freeze Past Tax Periods", "Seal filed quarters against any retrospective changes", "freeze historical fy tax filings close books", PermissionRiskBadge.DANGER, false)
            )
        ),
        // Module 6: Settings & Firm Profile (13)
        StaffPermissionModule(
            index = 6,
            key = "set",
            title = "Settings & Firm Profile",
            subtitle = "Firm GSTIN, numbering, bank & backup",
            items = listOf(
                StaffPermissionItem("t01", "set", "Modify Firm GSTIN & Registered Address", "Update primary corporate master details", "modify firm gstin legal business details", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("t02", "set", "Manage Multi-Branch Routing Hubs", "Add or decommission regional company branches", "manage multi-branch routing godown hubs", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("t03", "set", "Invoice Prefix & Numbering Sequencing", "Configure fiscal year prefix formulas (e.g. BB/26-27/001)", "invoice prefix numbering sequence series", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("t04", "set", "Configure Payment Gateways & Card EDC", "Link merchant credentials and settling bank accounts", "configure payment gateway pos razorpay pine", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("t05", "set", "Switch Active BharatQR / UPI Beneficiary", "Select authorized firm VPA for cashier terminal display", "manage upi qr accounts vpa bank details", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("t06", "set", "Create & Restore Encrypted System Backups", "Dump and re-seed financial database snapshots", "backup and restore ledger database encrypted", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("t07", "set", "Enforce Enterprise 2FA & Password Policy", "Set mandatory rotation cycles and authenticator policies", "system security policies 2fa enforcement", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("t08", "set", "Set Session Idle Timeout Thresholds", "Auto-logout counters after 15/30 minutes inactivity", "session timeout idle control mobile", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("t09", "set", "Customize Bill Layout & Print Templates", "Modify invoice header logos, footers and terms", "printer paper template thermal layout custom", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("t10", "set", "Execute Financial Year-End Rollover", "Transfer opening balances and close fiscal ledger", "close financial year fy rollover books", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("t11", "set", "Currency & Decimal Rounding Rules", "Switch nearest Rupee vs 2-decimal paise rounding", "currency decimal rounding paise precision", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("t12", "set", "Configure SMS & WhatsApp API Providers", "Manage DL-T templates and SMS balance credits", "notification sms gateway whatsapp alerts", PermissionRiskBadge.NONE, false),
                StaffPermissionItem("t13", "set", "Manage External REST APIs & Webhooks", "Generate developer API secret tokens", "api webhook management third party erp", PermissionRiskBadge.APPROVAL, false)
            )
        ),
        // Module 7: Approvals & Fiscal Overrides (8)
        StaffPermissionModule(
            index = 7,
            key = "appr",
            title = "Approvals & Fiscal Overrides",
            subtitle = "Backdating, credit bypass & write-offs",
            items = listOf(
                StaffPermissionItem("a01", "appr", "Approve Credit Note Exceeding ₹50,000", "Authorizes major sales reversals directly", "approve credit note 50k high value", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("a02", "appr", "Backdated Voucher Entry (> 7 Days Past)", "Post transactions to earlier closed calendar weeks", "backdated voucher entry 7 days past date", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("a03", "appr", "Bypass Customer Credit Limit Warnings", "Authorize sale even if buyer is strictly on credit hold", "bypass credit limit warning billing force", PermissionRiskBadge.SENSITIVE, true),
                StaffPermissionItem("a04", "appr", "Authorize Damaged Stock Write-Off", "Approve total removal of broken or lost SKUs", "stock discrepancy write-off godown", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("a05", "appr", "Unlock Locked Historical GST Filing Period", "Administrative bypass of statutory locked months", "override locked gstr period retrospective", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("a06", "appr", "Authorize Cash Payment > ₹10,000", "Exceeds Sec 40A(3) Income Tax cash ceiling", "authorize cash disbursement 10k section 40a3", PermissionRiskBadge.SENSITIVE, true),
                StaffPermissionItem("a07", "appr", "Force Reopen Audited Financial Year", "Rollback official final books of account", "force reopen closed financial year", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("a08", "appr", "Waive Overdue Commercial Interest Charges", "Cancel auto-accrued late interest penalties", "waive interest penalty on overdue bills", PermissionRiskBadge.NONE, false)
            )
        ),
        // Module 8: Audit Trail & Staff Security (6)
        StaffPermissionModule(
            index = 8,
            key = "audit",
            title = "Audit Trail & Staff Security",
            subtitle = "TLS logs, sessions, password reset & RBAC",
            items = listOf(
                StaffPermissionItem("u01", "audit", "View Immutable TLS Timestamped Logs", "Tamper-evident log of all operator keystrokes", "view immutable tls audit logs sec 35", PermissionRiskBadge.APPROVAL, false),
                StaffPermissionItem("u02", "audit", "Reset Staff Passwords & Revoke 2FA", "Recover locked-out employee accounts", "reset staff password and 2fa tokens", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("u03", "audit", "Terminate Active Operator Sessions", "Remote logout of compromised devices", "terminate active user sessions remote logout", PermissionRiskBadge.NONE, true),
                StaffPermissionItem("u04", "audit", "Export Security Log Archives", "Download regulatory compliance zip bundles", "export activity history security export", PermissionRiskBadge.SENSITIVE, false),
                StaffPermissionItem("u05", "audit", "Configure Custom RBAC Role Matrices", "Create and duplicate authorization presets", "manage granular rbac roles staff", PermissionRiskBadge.DANGER, false),
                StaffPermissionItem("u06", "audit", "Inspect IP & Geofence Login Logs", "Track geographic coordinates of mobile app logins", "inspect ip and geolocation security logs", PermissionRiskBadge.NONE, false)
            )
        )
    )

    val allPermissionIds: List<String> = modules.flatMap { mod -> mod.items.map { it.id } }

    fun defaultCheckedIds(): Set<String> =
        modules.flatMap { it.items }.filter { it.defaultChecked }.map { it.id }.toSet()

    fun presetPermissionsFor(roleKey: String, currentSelection: Set<String>): Set<String> {
        return when (roleKey) {
            "admin" -> allPermissionIds.toSet()
            "manager" -> allPermissionIds.take(64).toSet()
            "billing" -> allPermissionIds.take(28).toSet()
            "sales" -> {
                val salesCore = modules.first { it.key == "sales" }.items
                    .filter { it.risk == PermissionRiskBadge.NONE }
                    .map { it.id }
                val crmCore = modules.first { it.key == "crm" }.items
                    .filter { it.risk == PermissionRiskBadge.NONE }
                    .map { it.id }
                (salesCore + crmCore).take(18).toSet()
            }
            "inventory" -> {
                val invIds = modules.first { it.key == "inv" }.items.map { it.id }
                val purchCore = modules.first { it.key == "purch" }.items.take(9).map { it.id }
                (invIds + purchCore).take(22).toSet()
            }
            "custom" -> currentSelection
            else -> defaultCheckedIds()
        }
    }

    fun inferPresetKeyFromRole(role: String): String {
        val r = role.lowercase()
        return when {
            r.contains("admin") -> "admin"
            r.contains("manager") && !r.contains("inventory") -> "manager"
            r.contains("billing") || r.contains("cashier") -> "billing"
            r.contains("sales") -> "sales"
            r.contains("inventory") || r.contains("store") || r.contains("purchase") -> "inventory"
            else -> "custom"
        }
    }
}
