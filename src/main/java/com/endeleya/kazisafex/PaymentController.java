package com.endeleya.kazisafex;

import com.endeleya.kazisafex.BluetoothPrinterManager;
import com.endeleya.kazisafex.MainuiController;
import com.endeleya.kazisafex.PosController;
import com.endeleya.kazisafex.ProduitsController;
import com.endeleya.kazisafex.SerialPrinterManager;
import com.endeleya.kazisafex.tools.BluetoothPrintService;
import com.endeleya.kazisafex.tools.EscPosPrintSupport;
import com.endeleya.kazisafex.tools.SerialPrintService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fazecast.jSerialComm.SerialPort;
import com.github.anastaciocintra.escpos.EscPos;
import com.github.anastaciocintra.escpos.EscPosConst;
import com.github.anastaciocintra.escpos.Style;
import com.github.anastaciocintra.escpos.barcode.BarCodeWrapperInterface;
import com.github.anastaciocintra.escpos.barcode.QRCode;
import com.github.anastaciocintra.escpos.image.Bitonal;
import com.github.anastaciocintra.escpos.image.BitonalThreshold;
import com.github.anastaciocintra.escpos.image.CoffeeImage;
import com.github.anastaciocintra.escpos.image.CoffeeImageImpl;
import com.github.anastaciocintra.escpos.image.EscPosImage;
import com.github.anastaciocintra.escpos.image.ImageWrapperInterface;
import com.github.anastaciocintra.escpos.image.RasterBitImageWrapper;
import com.github.anastaciocintra.output.PrinterOutputStream;
import data.Abonnement;
import data.BaseModel;
import data.Category;
import data.Client;
import data.CompteTresor;
import data.core.TokenStore;
import data.Entreprise;
import data.LigneVente;
import data.Mesure;
import data.Produit;
import data.Recquisition;
import data.SaleAgregate;
import data.Traisorerie;
import data.Vente;
import data.core.KazisafeServiceFactory;
import data.dto.SyncErrorResponse;
import data.dto.UpsyncErrorParser;
import data.helpers.Mouvment;
import data.helpers.TypeTraisorerie;
import data.network.Kazisafe;
import delegates.CategoryDelegate;
import delegates.ClientDelegate;
import delegates.CompteTresorDelegate;
import delegates.LigneVenteDelegate;
import delegates.MesureDelegate;
import delegates.ProduitDelegate;
import delegates.RecquisitionDelegate;
import delegates.RepportDelegate;
import delegates.TraisorerieDelegate;
import delegates.VenteDelegate;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableNumberValue;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.print.Printer;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import javax.bluetooth.RemoteDevice;
import javax.imageio.ImageIO;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import org.apache.commons.lang3.StringUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import tools.CurrencyConverter;
import tools.ComboBoxAutoCompletion;
import tools.Constants;
import tools.DataId;
import tools.FileUtils;
import tools.MainUI;
import tools.NetLoockup;
import tools.PriceMaker;
import tools.SaleItemHelper;
import tools.SubscriptionUtil;
import tools.SyncEngine;
import tools.SyncLogger;
import tools.SyncRetryHandler;
import tools.Tables;
import tools.Util;
import tools.sync.MissingParentHealer;
import tools.sync.VenteDtoSyncer;
import services.utils.UserRoleRegistry;
import utilities.PDFUtils;
import java.util.stream.Collectors;

public class PaymentController
        implements Initializable {

    @FXML
    private Label txt_eval_sum_usd;
    @FXML
    private Label txt_bill_num_facture;
    @FXML
    private Label txt_bill_companyname;
    @FXML
    private Label txt_comp_adresse;
    @FXML
    private Label txt_comp_adresse_tel;
    @FXML
    private Label txt_bill_user;
    @FXML
    private Label txt_lbl_credit;
    @FXML
    private Label txt_bill_somme_credit;
    @FXML
    private Label txt_eval_sum_cdf;
    @FXML
    private Label txt_bill_date_vente;
    @FXML
    private Label txt_bill_somme_facture;
    @FXML
    private Label txt_bill_contact_entreprise;
    @FXML
    private Label txt_bill_cash_paid;
    @FXML
    private Label txt_reduction;
    @FXML
    private TextField tf_nominal_recu_usd;
    @FXML
    private TextField tf_nominal_recu_cdf;
    @FXML
    private TextField tf_arembourser_cdf;
    @FXML
    private TextField tf_arembourser_usd;
    @FXML
    private TextField tf_phone_client;
    @FXML
    private CheckBox chbx_print_receipt;
    @FXML
    private CheckBox chbx_print_thermal;
    @FXML
    private Label txt_reference_vente;
    @FXML
    private Label txt_print_status;
    @FXML
    private Label txt_nom_client;
    @FXML
    private Label txt_nom_client1;
    @FXML
    private Label txt_bill_comp_id;
    @FXML
    private Label txt_bill_comp_idnat;
    @FXML
    private Label txt_client_selected_pay;
    @FXML
    private Label captionusd;
    @FXML
    private Label captioncdf;
    @FXML
    private Label lbl_bt_count;
    @FXML
    private CheckBox chbx_bt_search;
    @FXML
    private ProgressIndicator pgi_bt_search;
    @FXML
    private DatePicker dpk_echeance_debt;
    @FXML
    private ComboBox<String> cbx_payment_mode;
    @FXML
    private ComboBox<Client> cbx_clients;
    @FXML
    private ComboBox<CompteTresor> cbx_comptes;
    @FXML
    private ComboBox<Printer> cbx_printers;
    @FXML
    TableView<LigneVente> tbl_bill_products;
    @FXML
    TableColumn<LigneVente, String> col_bill_qte;
    @FXML
    TableColumn<LigneVente, String> col_bill_designation;
    @FXML
    TableColumn<LigneVente, Number> col_bill_pu;
    @FXML
    TableColumn<LigneVente, Number> col_bill_prix_unit;
    @FXML
    ImageView img_vu_logo;
    @FXML
    TextField cliname;
    @FXML
    TextField tflibelle;
    @FXML
    CheckBox save2favorite;
    String messageForCustomer;
    ObservableList<Client> clients;
    ObservableList<CompteTresor> comptes;
    Client client;
    CompteTresor choosenComptTr;
    Printer defaultPrinter;
    List<LigneVente> venteItems;
    File f;
    Vente vente4save;
    Preferences pref;
    double taux2change;
    double sumCopy = 0.0;
    double cdf = 0.0;
    double revertCdf;
    double ff;
    double fd;
    double usd = 0.0;
    double revertUsd;
    double dt;
    private volatile boolean suppressListener = false;
    String user;
    String typecli;
    boolean print;
    Kazisafe kazisafe;
    private final VenteDtoSyncer venteSync = new VenteDtoSyncer();
    VBox vbx;
    @FXML
    private Pane pane_invoiced;
    @FXML
    private Pane pane_bill_sum_credit;
    @FXML
    private Pane pane_bill_cash_paid;
    @FXML
    AnchorPane billbed;
    private static int MAX_SALE_RETRY = 9;
    private int title_s;
    private int identite_s;
    private int body_s;
    private int footer_s;
    private int line_dashes;
    private double restCdf;
    private double debt;
    private double inCdf;
    private static PaymentController instance;
    private Entreprise entreprise;
    private PriceMaker maker;
    String entrepName;
    String idNat;
    String phonez;
    String adresse;
    String email;
    String nif;
    String rccm;
    String region;
    String role;
    int count_logic = 0;
    int copies = 1;
    @FXML
    private Label txt_print_status1;
    @FXML
    private Label txt_ebonus_remained;
    int WIDTH;
    int compteur = 0;
    Traisorerie svincss;
    CountDownLatch cdl = new CountDownLatch(1);
    private Stage dialogStage;
    private volatile boolean saleSaveSubmitted = false;
    @FXML
    private DatePicker dpk_date_vente;

    public PaymentController() {
        this.maker = new PriceMaker();
        instance = this;
    }

    public static PaymentController getInstance() {
        return instance;
    }

    private void initPref() {
        this.pref = Preferences.userNodeForPackage(SyncEngine.class);
        if (this.role == null) {
            this.role = this.pref.get("role", "Trader");
        }
        if (this.region == null) {
            this.region = this.pref.get("region", "Goma");
        }
        this.WIDTH = this.pref.getInt("print-lines-dashcount", 48);
        this.title_s = this.pref.getInt("print-title-size", 1);
        this.body_s = this.pref.getInt("print-body-size", 1);
        this.footer_s = this.pref.getInt("print-footer-size", 1);
        this.identite_s = this.pref.getInt("print-identite-size", 1);
        this.line_dashes = this.WIDTH;
        this.count_logic = this.pref.getInt("count-logic", 0);
        this.copies = this.pref.getInt("bill-copy", 1);
        this.entrepName = this.pref.get("ent_name", "unknown");
        this.rccm = this.pref.get("ent_ID", "Aucun");
        this.adresse = this.pref.get("ent_adresse", "aucune");
        this.email = this.pref.get("ent_email", "");
        this.idNat = this.pref.get("ent_idnat", "Aucun");
        this.nif = this.pref.get("ent_impot", "Aucun");
        this.phonez = this.pref.get("ent_phones", "");
        this.maker.refreshFromPreferences();
        this.taux2change = CurrencyConverter.activeRate();
        this.print = this.pref.getBoolean("print", true);
        this.role = UserRoleRegistry.getRole(this.pref);
        this.region = this.pref.get("region", "...");
    }

    public void printReceipt(String printerName, String storeName, String rccm,
            String invoiceNumber, List<LigneVente> itemx, double amountPaid, String customerName,
            String customerPhone, String currency, double rate) {
        Executors.newSingleThreadExecutor().submit(() -> {
            PrinterOutputStream pos = null;
            StringBuilder journal = new StringBuilder();
            try {
                if (printerName == null) {
                    SyncLogger.getInstance().logMessage("PaymentController.printReceipt",
                            "Aucune imprimante selectionnee, impression annulee.");
                    return;
                }
                List<LigneVente> items = new ArrayList<>();
                if (itemx != null) {
                    for (LigneVente lv : itemx) {
                        if (lv != null && lv.getDeletedAt() == null) {
                            items.add(lv);
                        }
                    }
                }
                int printableDots = EscPosPrintSupport.printableDotsOf(this.WIDTH);
                journal.append("===== Debut impression ticket =====\n");
                journal.append("Imprimante    : ").append(printerName).append('\n');
                journal.append("Facture       : ").append(invoiceNumber).append('\n');
                journal.append("Client        : ").append(customerName == null ? "" : customerName)
                        .append(" / ").append(customerPhone == null ? "" : customerPhone).append('\n');
                journal.append("Devise        : ").append(currency).append('\n');
                journal.append("Lignes        : ").append(items.size()).append('\n');
                journal.append("Largeur       : ").append(this.WIDTH).append(" car., ")
                        .append(printableDots).append(" points\n");
                SyncLogger.getInstance().logMessage("PaymentController.printReceipt (entete)", journal.toString());
                PrintService ps = PrinterOutputStream.getPrintServiceByName(printerName);
                pos = new PrinterOutputStream(ps);
                try (EscPos printer = new EscPos(pos)) {
                    printer.setCharacterCodeTable(EscPos.CharacterCodeTable.CP437_USA_Standard_Europe);
                    Style title = new Style().setJustification(EscPosConst.Justification.Center).setFontSize(this.title_s == 1 ? Style.FontSize._1 : (this.title_s == 2 ? Style.FontSize._2 : Style.FontSize._3), this.title_s == 1 ? Style.FontSize._1 : (this.title_s == 2 ? Style.FontSize._2 : Style.FontSize._3));
                    Style identite = new Style().setJustification(EscPosConst.Justification.Center).setFontSize(this.identite_s == 1 ? Style.FontSize._1 : (this.identite_s == 2 ? Style.FontSize._2 : Style.FontSize._3), this.identite_s == 1 ? Style.FontSize._1 : (this.identite_s == 2 ? Style.FontSize._2 : Style.FontSize._3));
                    Style body = new Style().setJustification(EscPosConst.Justification.Center).setFontSize(this.body_s == 1 ? Style.FontSize._1 : (this.body_s == 2 ? Style.FontSize._2 : Style.FontSize._3), this.body_s == 1 ? Style.FontSize._1 : (this.body_s == 2 ? Style.FontSize._2 : Style.FontSize._3));
                    Style pied = new Style().setJustification(EscPosConst.Justification.Center).setFontSize(this.footer_s == 1 ? Style.FontSize._1 : (this.footer_s == 2 ? Style.FontSize._2 : Style.FontSize._3), this.footer_s == 1 ? Style.FontSize._1 : (this.footer_s == 2 ? Style.FontSize._2 : Style.FontSize._3));
                    Style ephone = new Style().setJustification(EscPosConst.Justification.Center).setFontSize(Style.FontSize._1, Style.FontSize._1);
                    Style customer = new Style(printer.getStyle()).setBold(true).setUnderline(Style.Underline.OneDotThick);
                    Style right = new Style(printer.getStyle()).setJustification(EscPosConst.Justification.Right);
                    Style centerbold = new Style().setJustification(EscPosConst.Justification.Center).setBold(true);
                    if (this.f != null && this.f.exists()) {
                        try {
                            BufferedImage bimg = ImageIO.read(this.f);
                            if (bimg != null) {
                                // Le logo doit tenir dans la largeur imprimable. Sans cette
                                // reduction, le logo de remplacement 512x512 genere un raster
                                // de 32 Ko (64 octets par ligne x 512 lignes) alors qu'une
                                // imprimante 58mm ne fait que 384 points de large : son tampon
                                // deborde, elle jette des octets, se desynchronise du flux
                                // ESC/POS et le papier sort vide.
                                int originalWidth = bimg.getWidth();
                                int originalHeight = bimg.getHeight();
                                BufferedImage scaled = EscPosPrintSupport.scaleLogoToPaper(bimg, printableDots);
                                RasterBitImageWrapper imgWrapper = new RasterBitImageWrapper();
                                imgWrapper.setJustification(EscPosConst.Justification.Center);
                                printer.feed(1);
                                BitonalThreshold bitonal = new BitonalThreshold(100);
                                EscPosImage posimg = new EscPosImage((CoffeeImage) new CoffeeImageImpl(scaled), (Bitonal) bitonal);
                                int logoBytes = imgWrapper.getBytes(posimg).length;
                                journal.append("Logo          : ").append(originalWidth).append('x').append(originalHeight)
                                        .append(" px -> ").append(scaled.getWidth()).append('x').append(scaled.getHeight())
                                        .append(" px, ").append(logoBytes).append(" octets ESC/POS\n");
                                printer.write((ImageWrapperInterface) imgWrapper, posimg);
                            }
                        } catch (Exception e) {
                            SyncLogger.getInstance().log(e, "PaymentController.printReceipt");
                            journal.append("Logo          : ERREUR ").append(e).append('\n');
                            MainUI.notify(null, (String) "Attention", (String) "Veuillez mettre un bon logo (125X125px) au moins, pour votre facture", (long) 3L, (String) "warning");
                        }
                    }
                    printer.feed(1);
                    String companyName = this.entreprise.getNomEntreprise() == null || this.entreprise.getNomEntreprise().isBlank() ? this.entrepName : this.entreprise.getNomEntreprise();
                    printer.writeLF(title, companyName);
                    journal.append(companyName).append('\n');
                    String entRccm = this.entreprise.getIdentification() == null || this.entreprise.getIdentification().isBlank() ? this.rccm : this.entreprise.getIdentification();
                    String idnat = this.entreprise.getIdNat() == null || this.entreprise.getIdNat().isBlank() ? this.idNat : this.entreprise.getIdNat();
                    String impot = this.entreprise.getNumeroImpot() == null || this.entreprise.getNumeroImpot().isBlank() ? this.nif : this.entreprise.getNumeroImpot();
                    String adresse = this.entreprise.getAdresse() == null || this.entreprise.getAdresse().isBlank() ? this.adresse : this.entreprise.getAdresse();
                    String phones = this.entreprise.getPhones() == null || this.entreprise.getPhones().isBlank() || this.entreprise.getPhones().equals("-") ? this.phonez : this.entreprise.getPhones();
                    StringBuilder stateId = new StringBuilder();
                    if (entRccm != null && !entRccm.isBlank()) stateId.append("RCCM.").append(entRccm);
                    if (idnat != null && !idnat.isBlank()) stateId.append(" ID NAT.").append(idnat);
                    if (impot != null && !impot.isBlank() && !impot.equals("Aucun")) stateId.append(" NIF.").append(impot);
                    if (adresse != null && !adresse.isBlank() && !adresse.equals("aucune")) stateId.append("\nAdresse : ").append(adresse);
                    if (phones != null && !phones.isBlank() && !phones.equals("-")) stateId.append("\nTel: ").append(phones);
                    printer.writeLF(centerbold, stateId.toString());
                    journal.append(stateId).append('\n');
                    if (this.entreprise.getWebsite() != null) {
                        printer.writeLF(identite, this.entreprise.getWebsite());
                        journal.append(this.entreprise.getWebsite()).append('\n');
                    }
                    printer.writeLF(right, " Facture N.: " + this.vente4save.getReference());
                    journal.append(" Facture N.: ").append(this.vente4save.getReference()).append('\n');
                    LocalDateTime dv = this.vente4save.getDateVente();
                    DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
                    String dateStr = dv == null ? dtf.format(LocalDateTime.now()) : dtf.format(dv);
                    printer.writeLF(right, dateStr);
                    journal.append(dateStr).append('\n');
                    printer.write("Client : ");
                    String cliText = this.cliname.getText().isBlank() ? "Anonyme" : this.cliname.getText();
                    printer.writeLF(customer, cliText);
                    journal.append("Client : ").append(cliText).append('\n');
                    boolean isUSD = "USD".equalsIgnoreCase(currency);
                    DecimalFormat moneyFormat = isUSD ? new DecimalFormat("0.00") : new DecimalFormat("#,##0.00");
                    printer.writeLF("-".repeat(this.WIDTH));
                    journal.append("-".repeat(this.WIDTH)).append('\n');
                    double grandTotal = 0.0;
                    String mainCurrency = CurrencyConverter.normalize(currency);
                    // Une ligne par produit, meme si le stock a ete preleve sur
                    // plusieurs lots : les sous-lignes de decoupe sont regroupees
                    // en UNE seule ligne representative.
                    List<ReceiptLine> receiptLines = mergeReceiptLines(items);
                    journal.append("Lignes de vente: ").append(items == null ? 0 : items.size())
                            .append(" sous-ligne(s) -> ").append(receiptLines.size())
                            .append(" ligne(s) sur le ticket\n");
                    for (ReceiptLine item : receiptLines) {
                        Produit p = item.productId != null ? ProduitDelegate.findProduit((String) item.productId.getUid()) : null;
                        String productName = p != null ? (p.getNomProduit() + " " + (p.getModele() != null ? p.getModele() : "") + " " + (p.getTaille() != null ? p.getTaille() : "") + " " + (p.getMarque() != null ? p.getMarque() : "")) : "Produit inconnu";
                        List<String> nameLines = PaymentController.wrapText(productName, this.WIDTH);
                        for (int i = 0; i < nameLines.size(); ++i) {
                            String lineName = nameLines.get(i);
                            printer.writeLF(lineName);
                            journal.append(lineName).append('\n');
                            if (i != nameLines.size() - 1) {
                                continue;
                            }
                            double unitPrice = item.prixUnit != null ? CurrencyConverter.priceFromStorageUsd(item.prixUnit) : 0.0;
                            double lineTotal = CurrencyConverter.convert(
                                    CurrencyConverter.legacyUsdFromStorage(item.montantUsd, item.montantCdf),
                                    CurrencyConverter.USD, mainCurrency);
                            Mesure m = item.mesureId;
                            String priceStr = moneyFormat.format(unitPrice);
                            String qtyStr = "x" + item.quantite + (m != null ? " " + m.getDescription() : "");
                            String totalStr = moneyFormat.format(lineTotal);
                            int leftLen = this.WIDTH - (priceStr.length() + qtyStr.length() + totalStr.length() + 2);
                            String leftPad = " ".repeat(Math.max(0, leftLen));
                            String line = leftPad + priceStr + " " + qtyStr + " " + totalStr;
                            printer.writeLF(body, line);
                            journal.append(line);
                            if (item.parts() > 1) {
                                journal.append("   [regroupe ").append(item.parts()).append(" lots : ")
                                        .append(String.join(", ", item.lots)).append(']');
                            }
                            journal.append('\n');
                        }
                        grandTotal += CurrencyConverter.convert(
                                CurrencyConverter.legacyUsdFromStorage(item.montantUsd, item.montantCdf),
                                CurrencyConverter.USD, mainCurrency);
                    }
                    double convertedTotal = grandTotal;
                    double convertedPaid = amountPaid;
                    double convertedReste = convertedTotal - convertedPaid;
                    String separator = "-".repeat(this.WIDTH);
                    printer.writeLF(separator);
                    journal.append(separator).append('\n');
                    String totalLine = this.printLine("TOTAL:", convertedTotal, currency, moneyFormat);
                    printer.writeLF(pied, totalLine);
                    journal.append(totalLine).append('\n');
                    String paidLine = this.printLine("PAYÉ:", convertedPaid, currency, moneyFormat);
                    printer.writeLF(pied, paidLine);
                    journal.append(paidLine).append('\n');
                    if (convertedReste > 0.01) {
                        String resteLine = this.printLine("RESTE À PAYER:", convertedReste, currency, moneyFormat);
                        printer.writeLF(pied, resteLine);
                        journal.append(resteLine).append('\n');
                    } else if (convertedReste < -0.01) {
                        String tropLine = this.printLine("TROP PAYÉ:", -convertedReste, currency, moneyFormat);
                        printer.writeLF(pied, tropLine);
                        journal.append(tropLine).append('\n');
                    }
                    String operLine = "Operateur: " + this.user;
                    printer.writeLF(pied, operLine);
                    journal.append(operLine).append('\n');
                    boolean isavert = this.pref.getBoolean("averti", true);
                    if (isavert) {
                        printer.feed(1);
                        String text = "CHER CLIENT S.V.P,VEUILLEZ VERIFIER VOS PRODUITS A LA RECEPTION PAS DES RECLAMATIONS APRES";
                        String adsText = this.pref.get("ads_mesg", text);
                        printer.writeLF(centerbold, adsText);
                        journal.append(adsText).append('\n');
                    }
                    printer.writeLF(ephone, this.messageForCustomer);
                    journal.append(this.messageForCustomer).append('\n');
                    QRCode qrcode = new QRCode();
                    printer.feed(1);
                    qrcode.setSize(2);
                    qrcode.setJustification(EscPosConst.Justification.Center);
                    int qrBytes = qrcode.getBytes("https://www.endeleya.com").length;
                    journal.append("[QR code ").append(qrBytes).append(" octets]\n");
                    printer.write((BarCodeWrapperInterface) qrcode, "https://www.endeleya.com");
                    printer.feed(2);
                    printer.cut(EscPos.CutMode.FULL);
                }
                journal.append("===== Fin impression ticket =====");
                SyncLogger.getInstance().logMessage("PaymentController.printReceipt (contenu)", journal.toString());
            } catch (Exception exception) {
                journal.append("ERREUR : ").append(exception).append('\n');
                journal.append("===== Fin impression ticket (ECHEC) =====");
                SyncLogger.getInstance().logMessage("PaymentController.printReceipt (contenu)", journal.toString());
                SyncLogger.getInstance().log(exception, "PaymentController.printReceipt");
                Logger.getLogger(PaymentController.class.getName()).log(Level.SEVERE, "Erreur impression receipt", exception);
                Platform.runLater(() -> MainUI.notify(null, "Erreur", "Erreur lors de l'impression : " + exception.getMessage(), 4L, "error"));
            }
        });
    }


    public static List<String> wrapText(String text, int width) {
        ArrayList<String> lines = new ArrayList<String>();
        while (text.length() > width) {
            int breakPoint = text.lastIndexOf(32, width);
            if (breakPoint == -1) {
                breakPoint = width;
            }
            lines.add(text.substring(0, breakPoint));
            text = text.substring(breakPoint).stripLeading();
        }
        lines.add(text);
        return lines;
    }

    public String printCentered(String text) {
        int pad = (this.WIDTH - text.length()) / 2;
        return " ".repeat(Math.max(0, pad)) + text;
    }

    public String printLine(String label, double amount, String currency, DecimalFormat formatter) {
        String amountStr = formatter.format(currency.equals("USD") ? amount : (double) Math.round(amount)) + " " + currency;
        int spaces = this.WIDTH - label.length() - amountStr.length();
        return label + " ".repeat(Math.max(0, spaces)) + amountStr;
    }

    public void printQrCodeAscii(String data) {
        System.out.println("QRCODE ICI\n" + data);
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        SyncLogger.getInstance().log(new Exception( "Initialization... " ),
                "PaymentController.initialize");
        this.initPref();
        MainUI.setPattern(dpk_date_vente);
        this.cbx_payment_mode.setItems(FXCollections.observableArrayList(new String[]{TypeTraisorerie.CAISSE.name(),
            TypeTraisorerie.BANQUE.name(), "MOBILE MONEY", Mouvment.CREDIT.name(), Mouvment.CREDIT.name() + "+" 
                    + Mouvment.CASH.name()}));
        this.cbx_payment_mode.getSelectionModel().selectFirst();
        dpk_date_vente.setValue(LocalDate.now());
        this.maker.setTaux(this.taux2change);
        this.captioncdf.setText(CurrencyConverter.CDF);
        this.captionusd.setText(CurrencyConverter.USD);
        this.refreshSerialPrinters();
        SyncLogger.getInstance().log(new Exception( "Initialized" ),
                "PaymentController.initialize");
    }

    public void setEntreprise(Entreprise e) {
        SyncLogger.getInstance().log(new Exception( " - entrep " + e),
                "PaymentController.setEntreprise");
        String idnat;
        this.entreprise = e;
        if (this.entreprise == null) {
            return;
        }
        this.client = ClientDelegate.findAnonymousClient();
        this.txt_bill_companyname.setText(this.entreprise.getNomEntreprise());
        this.txt_comp_adresse.setText(this.entreprise.getAdresse());
        this.txt_bill_comp_id.setText("RCCM : " + this.entreprise.getIdentification());
        this.txt_bill_contact_entreprise.setText(this.entreprise.getEmail());
        String imp = this.entreprise.getNumeroImpot() == null ? "Aucun" : this.entreprise.getNumeroImpot();
        String string = idnat = this.entreprise.getIdNat() == null ? "Aucun" : this.entreprise.getIdNat();
        this.txt_bill_comp_idnat.setText((String) (!imp.equals("Aucun") && !idnat.equals("Aucun") ? "Imp\u00f4t:" + imp + " , IdNat:" + idnat : (!imp.equals("Aucun") && idnat.equals("Aucun") ? "Imp\u00f4t:" + imp : (imp.equals("Aucun") && !idnat.equals("Aucun") ? "IdNat:" + idnat : " "))));
        this.txt_comp_adresse_tel.setText("Tel:" + this.entreprise.getPhones());
        this.clients = dedupeClientsByName(
                (Collection) ClientDelegate.findClients());
        this.comptes = FXCollections.observableArrayList((Collection) CompteTresorDelegate.findCompteTresors((String) this.region));
        this.cbx_clients.setItems(this.clients);
        this.cbx_comptes.setItems(this.comptes);
        this.tbl_bill_products.setPlaceholder(new Label("Aucun article sur cette facture."));
        this.f = FileUtils.pointFile((String) (this.entreprise.getUid() + ".png"));
        if (!this.f.exists()) {
            File parent = this.f.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            try (InputStream is = MainuiController.class.getResourceAsStream("/icons/gallery.png")) {
                if (is != null) {
                    java.nio.file.Files.copy(is, this.f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ex) {
                SyncLogger.getInstance().log(ex, "PaymentController.setEntreprise");
                java.util.logging.Logger.getLogger(PaymentController.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
        Image image = null;
        try {
            image = new Image((InputStream) new FileInputStream(this.f));
            this.img_vu_logo.setImage(image);
            Util.centerImage((ImageView) this.img_vu_logo);
        } catch (FileNotFoundException ex) {
            SyncLogger.getInstance().log(ex, "PaymentController.setEntreprise");
            Logger.getLogger(ProduitsController.class.getName()).log(Level.SEVERE, null, ex);
        }
        new ComboBoxAutoCompletion(this.cbx_clients);
        new ComboBoxAutoCompletion(this.cbx_comptes);
    }

    private ObservableList<Printer> setToList(ObservableSet<Printer> osp) {
        ObservableList rst = FXCollections.observableArrayList();
        for (Printer p : osp) {
            rst.add(p);
        }
        return rst;
    }

    /**
     * Unifie les clients affiches en double dans la combobox de selection: le
     * client est identifie par son nom, les donnees du premier client (ou du
     * plus complet a egalite) sont conservees pour le nom donne.
     */
    private static ObservableList<Client> dedupeClientsByName(Collection<Client> all) {
        ObservableList<Client> result = FXCollections.observableArrayList();
        if (all == null) {
            return result;
        }
        java.util.Map<String, Client> byName = new java.util.LinkedHashMap<>();
        for (Client c : all) {
            if (c == null) {
                continue;
            }
            String name = c.getNomClient() == null ? "" : c.getNomClient().trim().toLowerCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            Client existing = byName.get(name);
            if (existing == null) {
                byName.put(name, c);
            } else {
                // Fusion basique : completer les donnees manquantes du garde avec le doublon.
                if (existing.getPhone() == null || existing.getPhone().isBlank()) {
                    existing.setPhone(c.getPhone());
                }
                if (existing.getAdresse() == null || existing.getAdresse().isBlank()) {
                    existing.setAdresse(c.getAdresse());
                }
                if (existing.getEmail() == null || existing.getEmail().isBlank()) {
                    existing.setEmail(c.getEmail());
                }
            }
        }
        result.addAll(byName.values());
        return result;
    }

    public void setClient(Client c) {
        // findAnonymousClient() renvoie null tant que la ligne "client anonyme"
        // n'existe pas en base (base neuve, jeu de donnees non initialise).
        // Dereferencer ici interrompait floatDialog() avant stage.showAndWait(),
        // donc l'ecran de paiement ne s'affichait jamais.
        SyncLogger.getInstance().log(new Exception( " - Obtained client " + c),
                "PaymentController.setClient");
        this.client = c == null ? ClientDelegate.findAnonymousClient() : c;
        if (this.client == null) {
            this.client = new Client("inconnu", "Client inconnu");
        }
        this.tf_phone_client.setText(
            this.client.getPhone() == null ? "" : this.client.getPhone());
        this.txt_client_selected_pay.setText(
            this.client.getNomClient() == null ? "Client inconnu" : this.client.getNomClient());
        // En cas de doublons unifies par nom, selectionner l'entree de la liste
        // qui porte le meme nom que le client choisi.
        Client listed = this.client;
        if (this.cbx_clients != null && this.cbx_clients.getItems() != null) {
            String selName = this.client.getNomClient() == null ? null
                    : this.client.getNomClient().trim().toLowerCase(Locale.ROOT);
            if (selName != null && !selName.isEmpty()) {
                for (Client c2 : this.cbx_clients.getItems()) {
                    if (c2.getNomClient() != null
                            && c2.getNomClient().trim().toLowerCase(Locale.ROOT).equals(selName)) {
                        listed = c2;
                        break;
                    }
                }
            }
        }
        this.cbx_clients.setValue(listed);
    }

    @FXML
    private void pickClient(Event evt) {
        String token = TokenStore.get();
        MainUI.floatDialog((String) "client.fxml", (int) 1090, (int) 537, (String) token, (Kazisafe) this.kazisafe, (Object[]) new Object[]{this.entreprise, this.region});
    }

    public void setLines(List<LigneVente> lig, Vente invoice) {
        SyncLogger.getInstance().log(new Exception( " - Ligneventes " + lig+" Vente = "+invoice),
                "PaymentController.setLines");
        Vente invoices;
        String token = TokenStore.get();
        this.messageForCustomer = this.pref.get("mesc", "Les marchandises vendues ne sont ni reprises ni echangees");
        this.kazisafe = KazisafeServiceFactory.createService((String) token);
        this.venteItems = new ArrayList<LigneVente>();

        Vente invoiceId = null;
        if (invoice != null && (invoices = VenteDelegate.findVente((int) invoice.getUid())) != null) {
            invoiceId = invoices;
        }
        List<LigneVente> lgvt = invoiceId == null ? lig : LigneVenteDelegate.findByReference(invoiceId.getUid());
        List<LigneVente> lignes = this.sortByPriceLength(lgvt);
        if (lignes == null) {
            lignes = new ArrayList<>();
        }
        if (invoiceId != null && "Drafted".equals(invoiceId.getObservation()) && lig != null) {
            lignes = lig;
        }
        double sommed = lignes.stream()
                .mapToDouble(l -> CurrencyConverter.legacyUsdFromStorage(l.getMontantUsd(), l.getMontantCdf())).sum();
        double sommef = CurrencyConverter.fromUsd(sommed, CurrencyConverter.CDF);
        final double totMain = CurrencyConverter.fromUsd(sommed, CurrencyConverter.mainCurrency());
        this.revertUsd = this.usd = sommed;
        this.cdf = sommef;
        this.revertCdf = this.cdf;
        this.sumCopy = totMain;
        this.txt_eval_sum_usd.setText(String.valueOf(this.usd));
        this.txt_eval_sum_cdf.setText(String.valueOf(BigDecimal.valueOf(this.cdf).setScale(0, RoundingMode.HALF_EVEN).doubleValue()));
        this.txt_bill_somme_facture.setText(CurrencyConverter.formatCompact(totMain) + " " + CurrencyConverter.mainCurrency());
        this.txt_bill_somme_credit.setText(CurrencyConverter.formatCompact(totMain) + " " + CurrencyConverter.mainCurrency());
        this.venteItems.clear();
        this.venteItems.addAll(lignes);
        int ref = 0;
        if (invoiceId == null) {
            String time = String.valueOf(System.currentTimeMillis());
            String lvid = String.valueOf(DataId.generateInt()).concat(time.substring(time.length() - 2, time.length()));
            ref = Integer.parseInt(lvid);
            this.pane_bill_cash_paid.setVisible(false);
            this.txt_bill_cash_paid.setVisible(false);
        } else {
            if (!"Drafted".equals(invoiceId.getObservation())) {
                this.tf_nominal_recu_usd.setText(String.valueOf(invoiceId.getMontantUsd()));
                this.tf_nominal_recu_cdf.setText(String.valueOf(Math.round(invoiceId.getMontantCdf())));
            }
            String payMode = invoiceId.getPayment() == null ? "" : invoiceId.getPayment();
            if (payMode.toUpperCase().contains("credit partiel".toUpperCase())) {
                this.pane_bill_cash_paid.setVisible(true);
                this.txt_bill_cash_paid.setVisible(true);
                String debtMain = CurrencyConverter.formatCompact(CurrencyConverter.debtInMainCurrency(invoiceId.getMontantDette(), invoiceId.getDeviseDette()));
                this.txt_bill_somme_credit.setText(debtMain);
                String totInMain = CurrencyConverter.formatCompact(
                        CurrencyConverter.legacyTotalInMainCurrency(
                                invoiceId.getMontantUsd(), invoiceId.getMontantCdf()));
                this.txt_bill_somme_facture.setText(totInMain);
                this.pane_bill_sum_credit.setVisible(true);
                this.txt_lbl_credit.setVisible(true);
            } else if (payMode.contains("Cash") || payMode.contains(TypeTraisorerie.ELECTRONIQUE.name()) || payMode.contains("Banque")) {
                this.pane_bill_cash_paid.setVisible(true);
                this.txt_bill_cash_paid.setVisible(true);
                this.pane_bill_sum_credit.setVisible(false);
                this.txt_lbl_credit.setVisible(false);
            } else {
                this.pane_bill_cash_paid.setVisible(false);
                this.txt_bill_cash_paid.setVisible(false);
                this.txt_bill_somme_credit.setText(CurrencyConverter.formatCompact(CurrencyConverter.debtInMainCurrency(invoiceId.getMontantDette(), invoiceId.getDeviseDette())));
                this.pane_bill_sum_credit.setVisible(true);
                this.txt_lbl_credit.setVisible(true);
            }
            ref = invoiceId.getUid();
            Client clt = null;
            if (invoiceId.getClientId() != null && invoiceId.getClientId().getUid() != null) {
                clt = ClientDelegate.findClient((String) invoiceId.getClientId().getUid());
            }
            if (clt == null) {
                clt = ClientDelegate.findAnonymousClient();
            }
            if (clt == null) {
                clt = new Client("inconnu", "Client inconnu");
            }
            String phone = clt.getPhone() == null ? "" : clt.getPhone();
            String nomClient = clt.getNomClient() == null || clt.getNomClient().isBlank() ? "Client inconnu" : clt.getNomClient();
            final Client resolvedClient = clt;
            this.txt_nom_client1.setText("Tel : " + (phone.length() < 8 ? "..." : phone));
            this.txt_nom_client.setText("Client : " + nomClient);
            // Also populate the cliname TextField and phone field so that
            // printReceipt / printBillViaBluetooth / printBillViaSerial read
            // the correct client name from the stored invoice, not stale UI state.
            Platform.runLater(() -> {
                this.cliname.setText(nomClient);
                this.tf_phone_client.setText(phone);
                this.client = resolvedClient;
            });
        }
        this.vente4save = new Vente(ref);
        int tbil = this.pref.getInt("tranzit_bill", -100);
        this.tf_nominal_recu_usd.textProperty().addListener((observable, oldValue, newValue) -> {
            if (this.suppressListener) return;
            double in_usd = Double.parseDouble(newValue.isEmpty() ? "0" : newValue);
            if (newValue.isEmpty() && this.tf_nominal_recu_cdf.getText().isEmpty()) {
                this.dt = this.usd;
                this.ff = 0.0;
                this.fd = 0.0;
                this.txt_eval_sum_usd.setText(String.valueOf(this.usd));
                this.txt_eval_sum_cdf.setText(String.valueOf(this.cdf));
                this.tf_arembourser_usd.setText("0");
                this.tf_arembourser_cdf.setText("0");
                this.vente4save.setMontantUsd(0.0);
                this.vente4save.setMontantCdf(0.0);
            } else if (!newValue.isEmpty() && this.tf_nominal_recu_cdf.getText().isEmpty()) {
                double restUsd = new BigDecimal(this.usd - in_usd).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
                double d = restCdf = CurrencyConverter.fromUsd(restUsd, CurrencyConverter.CDF);
                if (restUsd >= 0.0) {
                    this.txt_eval_sum_usd.setText(String.valueOf(restUsd));
                    this.txt_eval_sum_cdf.setText(String.valueOf(restCdf));
                    this.dt = restUsd;
                    this.fd = in_usd;
                    this.ff = 0.0;
                    this.tf_arembourser_cdf.setText("0");
                    this.tf_arembourser_usd.setText("0");
                } else {
                    double retour = Math.abs(restUsd);
                    this.fd = in_usd - retour;
                    this.dt = 0.0;
                    this.ff = 0.0;
                    this.txt_eval_sum_usd.setText("0");
                    this.txt_eval_sum_cdf.setText("0.0");
                    this.tf_arembourser_usd.setText("" + retour);
                    this.tf_arembourser_cdf.setText("" + new BigDecimal(Math.round(retour * this.taux2change)).setScale(2, RoundingMode.HALF_EVEN).doubleValue());
                }
                if (this.maker.isUsd()) {
                    this.vente4save.setMontantCdf(0.0);
                    this.vente4save.setMontantUsd(this.fd);
                } else if (this.maker.isCdf()) {
                    this.vente4save.setMontantCdf(this.fd);
                    this.vente4save.setMontantUsd(0.0);
                }
            } else if (newValue.isEmpty() && !this.tf_nominal_recu_cdf.getText().isEmpty()) {
                double restUsd;
                if (!StringUtils.isNumeric((CharSequence) this.tf_nominal_recu_cdf.getText())) {
                    return;
                }
                inCdf = Double.parseDouble(this.tf_nominal_recu_cdf.getText());
                restCdf = new BigDecimal(this.cdf - inCdf).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
                double d = restUsd = CurrencyConverter.toUsd(restCdf, CurrencyConverter.CDF);
                if (restCdf >= 0.0) {
                    this.txt_eval_sum_usd.setText(String.valueOf(restUsd));
                    this.txt_eval_sum_cdf.setText(String.valueOf(restCdf));
                    this.dt = restUsd;
                    this.fd = in_usd;
                    this.ff = inCdf;
                    this.tf_arembourser_cdf.setText("0.0");
                    this.tf_arembourser_usd.setText("0.0");
                } else {
                    double retour = Math.abs(restCdf);
                    this.fd = 0.0;
                    this.dt = 0.0;
                    this.ff = inCdf - retour;
                    this.txt_eval_sum_usd.setText("0.0");
                    this.txt_eval_sum_cdf.setText("0.0");
                    this.tf_arembourser_cdf.setText("" + retour);
                    this.tf_arembourser_usd.setText("" + new BigDecimal(retour / this.taux2change).setScale(2, RoundingMode.HALF_EVEN).doubleValue());
                }
                if (this.maker.isUsd()) {
                    this.vente4save.setMontantCdf((double) Math.round(this.ff));
                    this.vente4save.setMontantUsd(0.0);
                } else if (this.maker.isCdf()) {
                    this.vente4save.setMontantCdf(0.0);
                    this.vente4save.setMontantUsd(this.ff);
                }
            } else {
                double restCdf;
                if (!StringUtils.isNumeric((CharSequence) this.tf_nominal_recu_cdf.getText())) {
                    return;
                }
                inCdf = Double.parseDouble(this.tf_nominal_recu_cdf.getText());
                double converted = CurrencyConverter.toUsd(inCdf, CurrencyConverter.CDF);
                double nwInUsd = in_usd + converted;
                double restUsd = new BigDecimal(this.usd - nwInUsd).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
                double d = restCdf = CurrencyConverter.fromUsd(restUsd, CurrencyConverter.CDF);
                if (restUsd >= 0.0) {
                    this.txt_eval_sum_usd.setText(String.valueOf(Math.round(restUsd)));
                    this.txt_eval_sum_cdf.setText(String.valueOf(Math.round(restCdf)));
                    this.dt = restUsd;
                    this.fd = in_usd;
                    this.ff = inCdf;
                    this.tf_arembourser_cdf.setText("0");
                    this.tf_arembourser_usd.setText("0");
                } else {
                    double retour = Math.abs(restUsd);
                    this.fd = nwInUsd - retour;
                    this.dt = 0.0;
                    this.ff = 0.0;
                    this.txt_eval_sum_usd.setText("0.0");
                    this.txt_eval_sum_cdf.setText("0.0");
                    this.tf_arembourser_usd.setText("" + retour);
                    this.tf_arembourser_cdf.setText("" + (this.maker.isUsd() ? this.maker.usdToCdf(retour) : this.maker.cdfToUsd(retour)));
                }
                if (this.maker.isUsd()) {
                    this.vente4save.setMontantUsd(this.fd);
                } else if (this.maker.isCdf()) {
                    this.vente4save.setMontantCdf(this.fd);
                }
            }
            double debt = Double.parseDouble(this.txt_eval_sum_usd.getText());
            this.vente4save.setDeviseDette("USD");
            this.vente4save.setMontantDette(Double.valueOf(this.maker.isUsd() ? debt : debt / this.taux2change));
            if (debt > 0.0) {
                if (this.tf_nominal_recu_usd.getText().isEmpty()) {
                    this.cbx_payment_mode.getSelectionModel().select(3);
                    this.pane_bill_cash_paid.setVisible(false);
                    this.txt_bill_cash_paid.setVisible(false);
                } else {
                    double sin = Double.parseDouble(this.tf_nominal_recu_usd.getText());
                    double shown = sin > totMain ? totMain : sin;
                    this.txt_bill_somme_facture.setText(CurrencyConverter.formatCompact(shown) + " " + CurrencyConverter.mainCurrency());
                    this.pane_bill_cash_paid.setVisible(true);
                    this.txt_bill_cash_paid.setVisible(true);
                    this.cbx_payment_mode.getSelectionModel().select(4);
                }
                this.dpk_echeance_debt.setDisable(false);
                this.txt_bill_somme_credit.setText(CurrencyConverter.formatCompact(debt) + " " + CurrencyConverter.mainCurrency());
                this.pane_bill_sum_credit.setVisible(true);
                this.txt_lbl_credit.setVisible(true);
            } else {
                this.txt_bill_somme_facture.setText(CurrencyConverter.formatCompact(totMain) + " " + CurrencyConverter.mainCurrency());
                this.dpk_echeance_debt.setDisable(true);
                this.cbx_payment_mode.getSelectionModel().select(0);
                this.pane_bill_sum_credit.setVisible(false);
                this.txt_lbl_credit.setVisible(false);
            }
        });
        this.tf_nominal_recu_cdf.textProperty().addListener((observable, oldValue, newValue) -> {
            if (this.suppressListener) return;
            double in_cdf = Double.parseDouble(newValue.isEmpty() ? "0" : newValue);
            if (newValue.isEmpty() && this.tf_nominal_recu_usd.getText().isEmpty()) {
                this.txt_eval_sum_cdf.setText(String.valueOf(new BigDecimal(Math.round(this.cdf)).setScale(2, RoundingMode.HALF_EVEN).doubleValue()));
                this.txt_eval_sum_usd.setText(String.valueOf(new BigDecimal(this.usd).setScale(2, RoundingMode.HALF_EVEN).doubleValue()));
                this.dt = this.usd;
                this.ff = 0.0;
                this.fd = 0.0;
                this.tf_arembourser_usd.setText("0.0");
                this.tf_arembourser_cdf.setText("0.0");
                this.vente4save.setMontantCdf(0.0);
                this.vente4save.setMontantUsd(0.0);
            } else if (!newValue.isEmpty() && this.tf_nominal_recu_usd.getText().isEmpty()) {
                double restUsd;
                double restCdf = new BigDecimal(Math.round(this.cdf - in_cdf)).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
                double d = restUsd = CurrencyConverter.toUsd(restCdf, CurrencyConverter.CDF);
                if (restCdf >= 0.0) {
                    this.txt_eval_sum_usd.setText(String.valueOf(restUsd));
                    this.txt_eval_sum_cdf.setText(String.valueOf(restCdf));
                    this.dt = restUsd;
                    this.fd = 0.0;
                    this.ff = in_cdf;
                    this.tf_arembourser_cdf.setText("0");
                    this.tf_arembourser_usd.setText("0");
                } else {
                    double retour = Math.abs(restCdf);
                    this.fd = 0.0;
                    this.dt = 0.0;
                    this.ff = in_cdf - retour;
                    this.txt_eval_sum_usd.setText("0.0");
                    this.txt_eval_sum_cdf.setText("0.0");
                    this.tf_arembourser_cdf.setText("" + retour);
                    this.tf_arembourser_usd.setText("" + CurrencyConverter.round(retour / this.taux2change));
                }
                this.vente4save.setMontantCdf(this.ff);
                this.vente4save.setMontantUsd(0.0);
            } else if (newValue.isEmpty() && !this.tf_nominal_recu_usd.getText().isEmpty()) {
                double restCdf;
                if (!StringUtils.isNumeric((CharSequence) this.tf_nominal_recu_usd.getText())) {
                    return;
                }
                double in_usd = Double.parseDouble(this.tf_nominal_recu_usd.getText());
                double restUsd = new BigDecimal(this.usd - in_usd).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
                double d = restCdf = CurrencyConverter.fromUsd(restUsd, CurrencyConverter.CDF);
                if (restUsd >= 0.0) {
                    this.txt_eval_sum_usd.setText(String.valueOf(restUsd));
                    this.txt_eval_sum_cdf.setText(String.valueOf(restCdf));
                    this.dt = restUsd;
                    this.fd = in_usd;
                    this.ff = 0.0;
                    this.tf_arembourser_cdf.setText("0");
                    this.tf_arembourser_usd.setText("0");
                } else {
                    double retour = Math.abs(restUsd);
                    this.fd = in_usd - retour;
                    this.dt = 0.0;
                    this.ff = 0.0;
                    this.txt_eval_sum_usd.setText("0.0");
                    this.txt_eval_sum_cdf.setText("0.0");
                    this.tf_arembourser_usd.setText("" + retour);
                    this.tf_arembourser_cdf.setText("" + CurrencyConverter.round(retour * this.taux2change));
                }
                this.vente4save.setMontantCdf(0.0);
                this.vente4save.setMontantUsd(this.fd);
            } else {
                double restUsd;
                if (!StringUtils.isNumeric((CharSequence) this.tf_nominal_recu_usd.getText())) {
                    return;
                }
                double inUsd = Double.parseDouble(this.tf_nominal_recu_usd.getText());
                double converted = CurrencyConverter.toUsd(in_cdf, CurrencyConverter.CDF);
                double nwInUsd = inUsd + converted;
                double restUsd2 = new BigDecimal(this.usd - nwInUsd).setScale(2, RoundingMode.HALF_EVEN).doubleValue();
                double restCdf = CurrencyConverter.fromUsd(restUsd2, CurrencyConverter.CDF);
                double d = restUsd = restUsd2;
                if (restCdf >= 0.0) {
                    this.txt_eval_sum_usd.setText(String.valueOf(restUsd));
                    this.txt_eval_sum_cdf.setText(String.valueOf(restCdf));
                    this.dt = restUsd;
                    this.ff = in_cdf;
                    this.fd = inUsd;
                    this.tf_arembourser_cdf.setText("0.0");
                    this.tf_arembourser_usd.setText("0.0");
                } else {
                    double retour = Math.abs(restCdf);
                    this.fd = 0.0;
                    this.dt = 0.0;
                    this.ff = nwInUsd - retour;
                    this.txt_eval_sum_usd.setText("0.0");
                    this.txt_eval_sum_cdf.setText("0.0");
                    this.tf_arembourser_cdf.setText("" + retour);
                    this.tf_arembourser_usd.setText("" + CurrencyConverter.round(retour / this.taux2change));
                }
                this.vente4save.setMontantUsd(this.fd);
                this.vente4save.setMontantCdf(this.ff);
            }
            double debt = Double.parseDouble(this.txt_eval_sum_usd.getText());
            this.vente4save.setDeviseDette("USD");
            this.vente4save.setMontantDette(Double.valueOf(this.maker.isUsd() ? debt : debt / this.taux2change));
            if (debt > 0.0) {
                if (this.tf_nominal_recu_cdf.getText().isEmpty()) {
                    this.cbx_payment_mode.getSelectionModel().select(3);
                    this.pane_bill_cash_paid.setVisible(false);
                    this.txt_bill_cash_paid.setVisible(false);
                } else {
                    double sin = Double.parseDouble(this.tf_nominal_recu_cdf.getText());
                    double converted = BigDecimal.valueOf(sin / this.taux2change).setScale(2, 6).doubleValue();
                    double shown = converted > totMain ? totMain : converted;
                    this.txt_bill_somme_facture.setText(CurrencyConverter.formatCompact(shown) + " " + CurrencyConverter.mainCurrency());
                    this.cbx_payment_mode.getSelectionModel().select(4);
                    this.pane_bill_cash_paid.setVisible(true);
                    this.txt_bill_cash_paid.setVisible(true);
                }
                this.dpk_echeance_debt.setDisable(false);
                this.txt_bill_somme_credit.setText(CurrencyConverter.formatCompact(debt) + " " + CurrencyConverter.mainCurrency());
                this.pane_bill_sum_credit.setVisible(true);
                this.txt_lbl_credit.setVisible(true);
            } else {
                this.dpk_echeance_debt.setDisable(true);
                this.txt_bill_somme_facture.setText(CurrencyConverter.formatCompact(totMain) + " " + CurrencyConverter.mainCurrency());
                this.cbx_payment_mode.getSelectionModel().select(0);
                this.pane_bill_sum_credit.setVisible(false);
                this.txt_lbl_credit.setVisible(false);
            }
        });
        String reference = switch (this.count_logic) {
            case 1 -> {
                String leo = Constants.DATE_ONLY_FORMAT.format(new Date());
                String conu = this.pref.get("_time_bill", "-1");
                if (conu.equals(leo)) {
                    this.compteur = this.pref.getInt("_bill_counter_", 0);
                    if (tbil == -100) {
                        ++this.compteur;
                    }
                } else {
                    this.pref.put("_time_bill", leo);
                    if (tbil == -100) {
                        this.compteur = 1;
                    }
                }
                yield String.format("%06d", this.compteur);
            }
            case 2 -> {
                String mois = Constants.YEAR_AND_MONTH_FORMAT.format(new Date());
                String conu = this.pref.get("_time_bill", "-1");
                if (conu.equals(mois)) {
                    this.compteur = this.pref.getInt("_bill_counter_", 0);
                    if (tbil == -100) {
                        ++this.compteur;
                    }
                } else {
                    this.pref.put("_time_bill", mois);
                    if (tbil == -100) {
                        this.compteur = 1;
                    }
                }
                yield String.format("%06d", this.compteur);
            }
            case 3 -> {
                String mois = Constants.YEAR_ONLY_FORMAT.format(new Date());
                String conu = this.pref.get("_time_bill", "-1");
                if (conu.equals(mois)) {
                    this.compteur = this.pref.getInt("_bill_counter_", 0);
                    if (tbil == -100) {
                        ++this.compteur;
                    }
                } else {
                    this.pref.put("_time_bill", mois);
                    if (tbil == -100) {
                        this.compteur = 1;
                    }
                }
                yield String.format("%06d", this.compteur);
            }
            case 4 -> {
                this.compteur = this.pref.getInt("_bill_counter_", 0);
                if (tbil == -100) {
                    ++this.compteur;
                }
                yield String.format("%08d", this.compteur);
            }
            default ->
                String.valueOf(ref);
        };
        this.txt_reference_vente.setText(invoiceId == null ? "#" + reference : "#" + invoiceId.getReference());
        this.vente4save.setReference(reference);
        this.txt_bill_num_facture.setText(invoiceId == null ? "#" + reference : "#" + invoiceId.getReference());
        this.user = this.pref.get("operator", "User");
        this.txt_bill_user.setText("Agent : " + this.user);
        this.vente4save.setPayment("Paiement Cash");
        this.chbx_print_receipt.setSelected(this.print);
        this.chbx_print_receipt.selectedProperty().addListener((ChangeListener) new ChangeListener<Boolean>() {

            @Override
            public void changed(ObservableValue<? extends Boolean> observable, Boolean oldValue, Boolean newValue) {
                PaymentController.this.pref.putBoolean("print", newValue);
            }
        });
        this.configBillTable();
        this.cbx_payment_mode.getSelectionModel().selectedItemProperty().addListener((ChangeListener) new ChangeListener<String>() {
            @Override
            public void changed(ObservableValue<? extends String> observable, String oldValue, String newValue) {
                if (newValue.contains("CAISSE")) {
                    vente4save.setPayment("Paiement Cash");
                    dpk_echeance_debt.setDisable(true);
                    if (!txt_eval_sum_usd.getText().equals("0.0") && !txt_eval_sum_cdf.getText().equals("0.0")) {
                        txt_reduction.setVisible(true);
                        double dette = Double.parseDouble(txt_eval_sum_usd.getText());
                        double pred = BigDecimal.valueOf(dette / totMain * 100.0).setScale(1, RoundingMode.HALF_EVEN).doubleValue();
                        txt_lbl_credit.setText("R\u00e9duction : (" + pred + "%)");
                        txt_reduction.setText("R\u00e9duction : (" + pred + "%)");
                        vente4save.setMontantDette(Double.valueOf(0.0));
                    }
                } else if (newValue.contains("BANQUE")) {
                    vente4save.setPayment("Paiement par Banque");
                    dpk_echeance_debt.setDisable(true);
                    if (!txt_eval_sum_usd.getText().equals("0.0") && !txt_eval_sum_cdf.getText().equals("0.0")) {
                        txt_reduction.setVisible(true);
                        double dette = Double.parseDouble(txt_eval_sum_usd.getText());
                        double pred = BigDecimal.valueOf(dette / totMain * 100.0).setScale(1, RoundingMode.HALF_EVEN).doubleValue();
                        txt_lbl_credit.setText("R\u00e9duction : (" + pred + "%)");
                        txt_reduction.setText("R\u00e9duction : (" + pred + "%)");
                        vente4save.setMontantDette(Double.valueOf(0.0));
                    }
                } else if (newValue.equals("CREDIT")) {
                    vente4save.setPayment("Paiement a credit");
                    dpk_echeance_debt.setDisable(false);
                    txt_reduction.setVisible(false);
                    txt_lbl_credit.setText("Reste \u00e0 payer : ");
                    double debt = Double.parseDouble(txt_eval_sum_usd.getText());
                    vente4save.setMontantDette(Double.valueOf(debt));
                } else if (newValue.equals("MOBILE MONEY")) {
                    dpk_echeance_debt.setDisable(true);
                    vente4save.setPayment(TypeTraisorerie.ELECTRONIQUE.name());
                    if (!txt_eval_sum_usd.getText().equals("0.0") && !txt_eval_sum_cdf.getText().equals("0.0")) {
                        txt_reduction.setVisible(true);
                        double dette = Double.parseDouble(txt_eval_sum_usd.getText());
                        double pred = BigDecimal.valueOf(dette / totMain * 100.0).setScale(1, RoundingMode.HALF_EVEN).doubleValue();
                        txt_lbl_credit.setText("R\u00e9duction : (" + pred + "%)");
                        txt_reduction.setText("R\u00e9duction : (" + pred + "%)");
                        vente4save.setMontantDette(Double.valueOf(0.0));
                    }
                } else if (newValue.equals("CREDIT+CASH")) {
                    vente4save.setPayment("Paiement Credit partiel");
                    dpk_echeance_debt.setDisable(false);
                    txt_reduction.setVisible(false);
                    txt_lbl_credit.setText("Reste \u00e0 payer : ");
                    double debt = Double.parseDouble(txt_eval_sum_usd.getText());
                    vente4save.setMontantDette(Double.valueOf(debt));
                }
            }
        });
        this.tf_phone_client.textProperty().addListener((ChangeListener) new ChangeListener<String>() {

            @Override
            public void changed(ObservableValue<? extends String> observable, String oldValue, String newValue) {
                PaymentController.this.txt_nom_client1.setText("Tel : " + (newValue.isEmpty() ? "..." : (newValue.length() < 7 ? "NA" : newValue)));
            }
        });
        this.cliname.textProperty().addListener((ChangeListener) new ChangeListener<String>() {

            public void changed(ObservableValue<? extends String> observable, String oldValue, String newValue) {
                PaymentController.this.txt_nom_client.setText("Client : " + (newValue.isEmpty() ? "..." : newValue));
            }
        });
        this.cbx_clients.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                this.client = newValue;
                this.cliname.setText(this.client.getNomClient());
                this.tf_phone_client.setText(this.client.getPhone().length() > 7 ? this.client.getPhone() : "");
                this.typecli = this.client.getTypeClient();
                if (this.client.getTypeClient().equalsIgnoreCase("#3")) {
                    this.tflibelle.setPromptText("Entrer le numero de bon");
                    this.tf_nominal_recu_cdf.clear();
                    this.tf_nominal_recu_usd.clear();
                }
            }
        });
        this.venteItems.clear();
        this.venteItems.addAll(lignes);
        this.tbl_bill_products.setItems(FXCollections.observableArrayList((Collection) lignes));
        this.tbl_bill_products.setFixedCellSize(25.0);
        this.tbl_bill_products.prefHeightProperty().bind((ObservableValue) this.tbl_bill_products.fixedCellSizeProperty().multiply((ObservableNumberValue) Bindings.size((ObservableList) this.tbl_bill_products.getItems()).add(1.01)));
        this.tbl_bill_products.minHeightProperty().bind((ObservableValue) this.tbl_bill_products.prefHeightProperty());
        this.tbl_bill_products.maxHeightProperty().bind((ObservableValue) this.tbl_bill_products.prefHeightProperty());
        if (invoiceId == null) {
            this.txt_bill_date_vente.setText(LocalDateTime.now().toString());
        } else {
            this.txt_bill_date_vente.setText(invoiceId.getDateVente().toString());
        }
        this.txt_bill_num_facture.setText("Facture #" + (invoiceId == null ? this.vente4save.getReference() : invoiceId.getReference()));
        this.pane_invoiced.prefHeightProperty().bind((ObservableValue) this.tbl_bill_products.maxHeightProperty().add((ObservableNumberValue) Bindings.size((ObservableList) this.tbl_bill_products.getItems()).add(300)));
        this.pane_invoiced.minHeightProperty().bind((ObservableValue) this.pane_invoiced.prefHeightProperty());
        this.pane_invoiced.maxHeightProperty().bind((ObservableValue) this.pane_invoiced.prefHeightProperty());
        this.billbed.prefHeightProperty().bind((ObservableValue) this.pane_invoiced.maxHeightProperty().add(89));
        this.billbed.minHeightProperty().bind((ObservableValue) this.billbed.prefHeightProperty());
        this.billbed.maxHeightProperty().bind((ObservableValue) this.billbed.prefHeightProperty());
        MainUI.setPattern((DatePicker) this.dpk_echeance_debt);
        this.cbx_clients.setConverter((StringConverter) new StringConverter<Client>() {

            @Override
            public String toString(Client object) {
                return object == null ? null : object.getNomClient() + " " + (object.getPhone() == null ? "" : (object.getPhone().length() < 8 ? "" : object.getPhone()));
            }

            @Override
            public Client fromString(String string) {
                return PaymentController.this.cbx_clients.getItems().stream().filter(v -> (v.getNomClient() + " " + v.getPhone()).equalsIgnoreCase(string)).findFirst().orElse(null);
            }
        });
        this.cbx_printers.setConverter((StringConverter) new StringConverter<Printer>() {

            public String toString(Printer object) {
                return object == null ? null : object.getName();
            }

            public Printer fromString(String string) {
                return PaymentController.this.cbx_printers.getItems().stream().filter(v -> v.getName().equalsIgnoreCase(string)).findFirst().orElse(null);
            }
        });
        this.cbx_comptes.setConverter((StringConverter) new StringConverter<CompteTresor>() {

            public String toString(CompteTresor object) {
                return object == null ? null : object.getTypeCompte() + " " + object.getBankName() + " " + object.getNumeroCompte();
            }

            public CompteTresor fromString(String string) {
                return PaymentController.this.cbx_comptes.getItems().stream().filter(obj -> (obj.getTypeCompte() + " " + obj.getBankName() + " " + obj.getNumeroCompte()).equalsIgnoreCase(string)).findFirst().orElse(null);
            }
        });
        this.cbx_comptes.getSelectionModel().select(0);
        this.cbx_comptes.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                this.choosenComptTr = newValue;
            }
        });
        this.choosenComptTr = (CompteTresor) this.cbx_comptes.getValue();
        ObservableSet osp = Printer.getAllPrinters();
        System.out.println("Printewrs count " + osp.size());
        this.cbx_printers.setItems(this.setToList((ObservableSet<Printer>) osp));
        String prn = this.pref.get("def-printer", null);
        this.defaultPrinter = this.getPrinterByName(prn);
        if (this.defaultPrinter == null) {
            this.defaultPrinter = Printer.getDefaultPrinter();
        }
        this.cbx_printers.getSelectionModel().select(this.defaultPrinter);
        this.cbx_printers.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                this.defaultPrinter = newVal;
                this.pref.put("def-printer", this.defaultPrinter.getName());
            }
        });
        this.kazisafe.getAbonnements().enqueue((Callback) new Callback<List<Abonnement>>() {

            public void onResponse(Call<List<Abonnement>> call, Response<List<Abonnement>> rspns) {
                if (rspns.isSuccessful()) {
                    List<Abonnement> abns = (List) rspns.body();
                    services.subscription.SubscriptionStore.save(abns);
                    block10:
                    for (Abonnement abn : abns) {
                        String typeAb;
                        String etat = abn.getEtat();
                        switch (typeAb = abn.getTypeAbonnement()) {
                            case "Gold", "Metal", "Super gold" -> {
                                PaymentController.this.pref.put("type-sub", typeAb);
                                String status = SubscriptionUtil.computeStatus((Abonnement) abn);
                                Duration time = SubscriptionUtil.remainingDuration((Abonnement) abn);
                                if (time.minusDays(7L).isZero()) {
                                    MainUI.notify(null, (String) "Attention", (String) "Le cr\u00e9dit Kazisafe (Record) expire bient\u00f4t, pensez \u00e0 le renouveller", (long) 5L, (String) "warning");
                                }
                                long max = SubscriptionUtil.nextSubscriptionMillis((Abonnement) abn);
                                System.err.println("Abonnement total " + max + " rest " + time.toMillis());
                                PaymentController.this.pref.putDouble("sub", max);
                                PaymentController.this.pref.put("etat-sub", etat);
                                if (status.equals("Expiree")) {
                                    continue block10;
                                }
                                MainUI.notifySync((String) "Kazisafe-Abonnement", (String) ("Activation souscription " + typeAb + " faite avec succes"), (String) "Notification de souscription au service kazisafe");
                            }
                            case "PRO" -> {
                                double nombreOper = abn.getNombreOperation();
                                PaymentController.this.pref.put("pro-sub", typeAb);
                                PaymentController.this.pref.putDouble("subscripro", nombreOper);
                                PaymentController.this.pref.put("pro-etat", etat);
                                Platform.runLater(() -> PaymentController.this.txt_ebonus_remained.setText("eBonus restant: " + nombreOper + " clients"));
                            }
                        }
                    }
                }
            }

            public void onFailure(Call<List<Abonnement>> call, Throwable thrwbl) {
                System.err.println("No network");
            }
        });
    }

    private Printer getPrinterByName(String name) {
        if (name == null) {
            return null;
        }
        ObservableSet<Printer> printers = Printer.getAllPrinters();
        for (Printer printer : printers) {
            if (!printer.getName().equals(name)) {
                continue;
            }
            return printer;
        }
        return null;
    }

    private List<LigneVente> sortByPriceLength(List<LigneVente> lvx) {
        LigneVente[] lvs = this.ligneVenteToArray(lvx);
        for (int i = 0; i < lvs.length; ++i) {
            String p1 = String.valueOf(lvs[i].getPrixUnit());
            for (int x = 0; x < lvs.length; ++x) {
                String p2 = String.valueOf(lvs[x].getPrixUnit());
                if (p1.length() <= p2.length()) {
                    continue;
                }
                LigneVente tmp = lvs[i];
                lvs[i] = lvs[x];
                lvs[x] = tmp;
            }
        }
        return Arrays.asList(lvs);
    }

    public void configBillTable() {
        this.col_bill_designation.setCellValueFactory(param -> {
            LigneVente r = (LigneVente) param.getValue();
            Produit pr = ProduitDelegate.findProduit((String) r.getProductId().getUid());
            return new SimpleStringProperty(pr.getNomProduit() + " " + (pr.getMarque() == null ? "" : pr.getMarque()) + " " + (pr.getModele() == null ? "" : pr.getModele()) + " " + (pr.getTaille() == null ? "" : pr.getTaille()) + " " + (pr.getCouleur() == null ? "" : pr.getCouleur()));
        });
        this.col_bill_qte.setCellValueFactory(param -> {
            LigneVente r = (LigneVente) param.getValue();
            Mesure m = r.getMesureId();
            Mesure mzr = MesureDelegate.findMesure((String) m.getUid());
            return new SimpleStringProperty(r.getQuantite() + " " + mzr.getDescription());
        });
        this.col_bill_pu.setCellValueFactory(param -> {
            LigneVente r = (LigneVente) param.getValue();
            return new SimpleDoubleProperty(r.getPrixUnit().doubleValue());
        });
        this.col_bill_prix_unit.setCellValueFactory(param -> {
            LigneVente r = (LigneVente) param.getValue();
            return new SimpleDoubleProperty(r.getMontantUsd());
        });
    }

    @FXML
    public void printInvoice(Event e) {
        Vente vx = VenteDelegate.findVente((int) this.vente4save.getUid());
        if (vx == null) {
            MainUI.notify(null, (String) "Erreur", (String) "Impossible d'imprimer une vente non enregistr\u00e9e", (long) 4L, (String) "error");
            return;
        }
        if (this.chbx_print_thermal.isSelected()) {
            this.print();
        } else {
            // Always fetch fresh items from DB to guarantee all ligne_ventes are printed,
            // even when the in-memory venteItems list was cleared or is stale.
            List<LigneVente> items = LigneVenteDelegate.findByReference(vx.getUid());
            if (this.defaultPrinter != null) {
                double paid = this.maker.isUsd() ? this.toUsd() : this.toCdf();
                // Prefer the client from the persisted Vente record so that "Voir la facture"
                // always shows the correct client, regardless of cliname TextField state.
                Client cl = ClientDelegate.findClient((String) vx.getClientId().getUid());
                if (cl == null) cl = vx.getClientId();
                System.out.println("Printing...");
                String nomCl = cl.getNomClient();
                this.printReceipt(this.defaultPrinter.getName(), this.entrepName, this.rccm, vx.getReference(), items, paid, nomCl, cl.getPhone(), this.maker.getMainCurrency(), this.taux2change);
            }
        }
    }

    /**
     * Ligne de facture agregee : represente UNE seule ligne du ticket, quel que
     * soit le nombre de lots depuis lesquels le stock a ete preleve.
     */
    private static final class ReceiptLine {
        final Produit productId;
        final Mesure mesureId;
        final Double prixUnit;
        double quantite;
        double montantUsd;
        double montantCdf;
        final Set<String> lots = new LinkedHashSet<>();

        ReceiptLine(LigneVente src) {
            this.productId = src.getProductId();
            this.mesureId = src.getMesureId();
            this.prixUnit = src.getPrixUnit();
            this.quantite = src.getQuantite();
            this.montantUsd = src.getMontantUsd();
            this.montantCdf = src.getMontantCdf();
            addLot(src);
        }

        void add(LigneVente src) {
            this.quantite += src.getQuantite();
            this.montantUsd += src.getMontantUsd();
            this.montantCdf += src.getMontantCdf();
            addLot(src);
        }

        private void addLot(LigneVente src) {
            String lot = src.getNumlot();
            if (lot != null && !lot.isBlank()) {
                this.lots.add(lot);
            }
        }

        /** Nombre de sous-lignes de decoupe regroupees dans cette ligne. */
        int parts() {
            return this.lots.isEmpty() ? 1 : this.lots.size();
        }
    }

    /**
     * Regroupe les sous-lignes de vente decoupees par lot en une seule ligne
     * representative par produit.
     *
     * <p>Quand le stock d'un produit est eparpille sur plusieurs lots,
     * {@link #buildSaleParts} persiste une ligne {@link LigneVente} par lot.
     * Sans regroupement, un article achete en 5 unites puis consomme sur 3 lots
     * apparaitrait 3 fois sur le ticket, sur le PDF et dans le journal, pour une
     * meme ligne de vente. La cle de regroupement est
     * (produit, unite, prix unitaire) : deux lignes au meme produit mais a des
     * prix differents restent deux lignes distinctes, ce qui reste coherent.
     * L'ordre d'apparition du panier est preserve.
     */
    private static List<ReceiptLine> mergeReceiptLines(List<LigneVente> lines) {
        List<ReceiptLine> merged = new ArrayList<>();
        if (lines == null || lines.isEmpty()) {
            return merged;
        }
        Map<String, ReceiptLine> byKey = new LinkedHashMap<>();
        for (LigneVente line : lines) {
            if (line == null) {
                continue;
            }
            String key = (line.getProductId() != null ? line.getProductId().getUid() : "?")
                    + "|" + (line.getMesureId() != null ? line.getMesureId().getUid() : "?")
                    + "|" + line.getPrixUnit();
            ReceiptLine existing = byKey.get(key);
            if (existing == null) {
                ReceiptLine created = new ReceiptLine(line);
                byKey.put(key, created);
                merged.add(created);
            } else {
                existing.add(line);
            }
        }
        return merged;
    }

    private double toUsd() {
        double paidus = 0.0;
        double paidcd = 0.0;
        if (!this.tf_nominal_recu_usd.getText().isBlank()) {
            paidus = Double.parseDouble(this.tf_nominal_recu_usd.getText());
        }
        if (!this.tf_nominal_recu_cdf.getText().isBlank()) {
            paidcd = Double.parseDouble(this.tf_nominal_recu_cdf.getText()) / this.taux2change;
        }
        return paidus + paidcd;
    }

    private double toCdf() {
        double paidus = 0.0;
        double paidcd = 0.0;
        if (!this.tf_nominal_recu_usd.getText().isBlank()) {
            paidus = Double.parseDouble(this.tf_nominal_recu_usd.getText()) * this.taux2change;
        }
        if (!this.tf_nominal_recu_cdf.getText().isBlank()) {
            paidcd = Double.parseDouble(this.tf_nominal_recu_cdf.getText());
        }
        return Math.round(paidus + paidcd);
    }

    private void print() {
        ExecutorService exec = Executors.newSingleThreadExecutor();
        exec.submit(() -> this.createPdfBill(this.entreprise, this.vente4save, this.client));
        exec.shutdown();
    }

    @FXML
    public void saveVente(Event et) {
        if (dialogStage == null && et != null && et.getSource() instanceof Node) {
            try {
                dialogStage = (Stage) ((Node) et.getSource()).getScene().getWindow();
            } catch (Exception ignored) {
                SyncLogger.getInstance().log(ignored, "PaymentController.saveVente");
            }
        }
        if (!((String) this.cbx_payment_mode.getValue()).equals("CREDIT") && this.choosenComptTr == null) {
            MainUI.notify(null, (String) "Erreur", (String) "Veuillez selectionner le compte de tresorerie puis continuer", (long) 4L, (String) "error");
            return;
        }
        List vxs = VenteDelegate.findByRef((String) this.vente4save.getReference(), (LocalDate) LocalDate.now());
        if (!vxs.isEmpty() && !((Vente) vxs.get(0)).getObservation().equals("Drafted")) {
            MainUI.notify(null, (String) "Erreur", (String) "La vente ayant le m\u00eame num\u00e9ro de facture existe d\u00e9j\u00e0", (long) 4L, (String) "error");
            return;
        }
        if (this.typecli != null && this.typecli.equals("#3") && this.tflibelle.getText().isEmpty()) {
            MainUI.notify(null, (String) "Erreur", (String) "Veuillez entrer le numero de bon de l'abonne puis reesayer", (long) 4L, (String) "error");
            return;
        }
        String type = this.pref.get("type-sub", " ");
        String dev = this.pref.get("mainCur", "USD");
        String pm = this.vente4save.getPayment();
        if (this.tf_nominal_recu_usd.getText().isEmpty() && this.tf_nominal_recu_cdf.getText().isEmpty()) {
            this.dpk_echeance_debt.setDisable(false);
            this.cbx_payment_mode.getSelectionModel().select(3);
        }
        if (this.dpk_echeance_debt.getValue() == null && ((String) this.cbx_payment_mode.getValue()).contains("CREDIT") && this.tf_nominal_recu_usd.getText().isEmpty() && this.tf_nominal_recu_cdf.getText().isEmpty()) {
            this.dpk_echeance_debt.setDisable(false);
            MainUI.notify(null, (String) "Erreur", (String) "Entrer la date valide de l'echeance de la dette", (long) 4L, (String) "erreur");
            return;
        }
        this.vente4save.setRegion(this.region);
        this.vente4save.setDeviseDette(this.maker.getMainCurrency());
        if (type.equalsIgnoreCase("Gold") || type.equalsIgnoreCase("Super Gold")) {
            this.vente4save.setObservation("YES");
        } else {
            this.vente4save.setObservation("NON");
        }
        if (((String) this.cbx_payment_mode.getValue()).equals("CREDIT+CASH")) {
            if (this.dpk_echeance_debt.getValue() == null || this.tf_phone_client.getText().isEmpty() || this.cliname.getText().isEmpty()) {
                MainUI.notify(null, (String) "Erreur", (String) "La date de l'\u00e9ch\u00e9ance, le t\u00e9l\u00e9phone du client et son nom sont obligatoires", (long) 4L, (String) "error");
                return;
            }
            debt = Double.parseDouble(this.txt_eval_sum_usd.getText());
            this.vente4save.setDeviseDette(this.maker.getMainCurrency());
            this.vente4save.setMontantDette(Double.valueOf(debt));
            this.vente4save.setPayment("Paiement Credit partiel");
            this.vente4save.setEcheance((LocalDate) this.dpk_echeance_debt.getValue());
        } else if (((String) this.cbx_payment_mode.getValue()).equals("CREDIT")) {
            if (this.dpk_echeance_debt.getValue() == null || this.tf_phone_client.getText().isEmpty() || this.cliname.getText().isEmpty()) {
                MainUI.notify(null, (String) "Erreur", (String) "La date de l'\u00e9ch\u00e9ance, le t\u00e9l\u00e9phone du client et son nom sont obligatoires", (long) 4L, (String) "error");
                return;
            }
            debt = Double.parseDouble(this.txt_eval_sum_usd.getText());
            this.vente4save.setDeviseDette(this.maker.getMainCurrency());
            this.vente4save.setMontantDette(Double.valueOf(debt));
            this.vente4save.setPayment("Paiement a credit");
            this.vente4save.setMontantCdf(0.0);
            this.vente4save.setMontantUsd(0.0);
            this.vente4save.setEcheance((LocalDate) this.dpk_echeance_debt.getValue());
        }
        if (!(this.dpk_echeance_debt.isDisabled() || 
                !this.tf_phone_client.getText().isEmpty() && 
                StringUtils.isNumeric((CharSequence) this.tf_phone_client.getText()))) {
            MainUI.notify(null, (String) "Erreur", (String) "Le num\u00e9ro de t\u00e9l\u00e9phone du client est obligatoire,c'est pour lui rapeller par SMS de vous payer dans le d\u00e9lai", (long) 4L, (String) "error");
            return;
        }
        if (!this.tf_phone_client.getText().isEmpty() || !this.cliname.getText().isEmpty()) {
            String phon = this.tf_phone_client.getText().isEmpty() ? String.valueOf((int) (Math.random() * 10000.0)) : this.tf_phone_client.getText();
            String namecli = this.cliname.getText().isEmpty() ? "Unknown" : this.cliname.getText();
            List clts = ClientDelegate.findClientByPhone((String) (phon.contains("\\+243") ? phon.replaceAll("\\+243", "0") : phon));
            if (clts.isEmpty()) {
                if (StringUtils.isNumeric((CharSequence) phon)) {
                    this.client = new Client(DataId.generate());
                    this.client.setPhone(phon.contains("\\+243") ? phon.replaceAll("\\+243", "0") : phon);
                    this.client.setNomClient(namecli);
                    this.client.setAdresse("Unknown");
                    this.client.setEmail("Unknown");
                    this.client.setTypeClient("Consommateur");
                    this.client.setParentId(ClientDelegate.findAnonymousClient());
                    Client customer = ClientDelegate.saveClient((Client) this.client);
                    Executors.newCachedThreadPool().submit(() -> {
                        try {
                            this.saveClientByHttp(customer);
                        } catch (IOException ex) {
                            SyncLogger.getInstance().log(ex, "PaymentController.saveVente");
                            Logger.getLogger(PaymentController.class.getName()).log(Level.SEVERE, null, ex);
                        }
                    });
                }
            } else {
                this.client = (Client) clts.get(0);
            }
        }
        this.saleSaveSubmitted = true;
        CompletableFuture.runAsync(() -> {
            try {
                this.vente4save.setDateVente(dpk_date_vente.getValue().atTime(LocalTime.now()));
                this.vente4save.setRegion(this.region);
                this.vente4save.setLibelle(this.tflibelle.getText().isEmpty()
                        ? "Vente - Ref  " + this.vente4save.getReference() : this.tflibelle.getText());
                this.vente4save.setLatitude(0.0);
                this.vente4save.setLongitude(0.0);

                if (this.vente4save != null) {
                    Vente vtx;
                    this.vente4save.setClientId(this.client);
                    // Finalisation Drafted -> vente normale : hard-delete les lignes
                    // soft-deleted (deletedAt non nul) laissees par saveCart afin de ne
                    // garder que les lignes actives (sans deletedAt).
                    LigneVenteDelegate.hardDeleteSoftDeletedByReference(this.vente4save.getUid());
                    Map<String, Double> lotAvailablePiecesCache = new HashMap<>();
                    if (!this.clients.contains(this.client) && this.save2favorite.isSelected()) {
                        this.clients.add(this.client);
                    }
                    List<LigneVente> saleParts = new ArrayList<>();
                    List<SaleAgregate> saleMetrics = new ArrayList<>();
                    Vente vent;
                    if ((vtx = VenteDelegate.findVente(this.vente4save.getUid())) == null) {
                        for (LigneVente ligneVente : this.venteItems) {
                            this.buildSaleParts(ligneVente, this.vente4save, dev, lotAvailablePiecesCache, saleParts, saleMetrics);
                        }
                        vent = VenteDelegate.saveSaleAtomically(this.vente4save, saleParts, saleMetrics, false, List.of());
                    } else {
                        List<LigneVente> lvs = LigneVenteDelegate.findByReference(this.vente4save.getUid());
                        System.out.println("Venty " + this.vente4save.getLibelle());
                        if (lvs != null && !lvs.isEmpty()) {
                            for (LigneVente i : this.venteItems) {
                                this.buildSaleParts(i, this.vente4save, dev, lotAvailablePiecesCache, saleParts, saleMetrics);
                            }
                        }
                        vent = VenteDelegate.saveSaleAtomically(this.vente4save, saleParts, saleMetrics, true, lvs);
                    }
                    LocalDate leo = LocalDate.now();
                    for (LigneVente part : saleParts) {
                        RecquisitionDelegate.fixUndesiredRecqusitionOf(leo, leo, region);
                        RecquisitionDelegate.rectifyStock(part.getProductId(), leo, leo, region, part.getNumlot());
                    }
                    System.out.println("Ventitem count : " + this.venteItems.size()
                            + " saleParts count : " + saleParts.size());
                    this.vente4save.setLigneVenteList(saleParts.isEmpty() ? this.venteItems : saleParts);
                    this.pref.putInt("_bill_counter_", this.compteur);
                    this.pref.putInt("tranzit_bill", -100);
                    if (!((String) this.cbx_payment_mode.getValue()).equals("CREDIT")) {
                        LocalDate ldt = this.vente4save.getDateVente().toLocalDate();
                        Traisorerie trzr = TraisorerieDelegate.findExistingOf("BE" + Constants.dateTodayRef(ldt), ldt, this.choosenComptTr.getUid(), this.region);
                        double d = VenteDelegate.sumUsdSaleOf(ldt, ldt, this.region);
                        double sumCdf = VenteDelegate.sumCdfSaleOf(ldt, ldt, this.region);
                        double balcdf = TraisorerieDelegate.findCurrentBalanceCdf(this.choosenComptTr.getUid(), ldt, ldt, this.region);
                        double balusd = TraisorerieDelegate.findCurrentBalanceUsd(this.choosenComptTr.getUid(), ldt, ldt, this.region);
                        System.err.println("comptresor " + ((CompteTresor) this.cbx_comptes.getValue()).getIntitule() + " " + balcdf + " usdb " + balusd);
                        if (trzr == null) {
                            trzr = new Traisorerie(DataId.generate());
                            trzr.setDate(LocalDateTime.now());
                            trzr.setLibelle("Ventes journalier");
                            trzr.setMontantCdf(sumCdf);
                            trzr.setMontantUsd(d);
                            trzr.setMouvement(Mouvment.AUGMENTATION.name());
                            trzr.setReference("BE" + Constants.dateTodayRef(ldt));
                            trzr.setTypeTresorerie(TypeTraisorerie.CAISSE.name());
                            trzr.setRegion(this.region);
                            trzr.setTresorId(this.choosenComptTr);
                            trzr.setSoldeCdf(balcdf + this.vente4save.getMontantCdf());
                            trzr.setSoldeUsd(balusd + this.vente4save.getMontantUsd());
                            this.svincss = TraisorerieDelegate.saveTraisorerie(trzr);
                        } else {
                            trzr.setLibelle("Ventes journalier");
                            trzr.setMontantCdf(sumCdf);
                            trzr.setMontantUsd(d);
                            trzr.setDate(LocalDateTime.now());
                            trzr.setMouvement(Mouvment.AUGMENTATION.name());
                            trzr.setTresorId(this.choosenComptTr);
                            trzr.setTypeTresorerie(TypeTraisorerie.CAISSE.name());
                            trzr.setSoldeCdf(balcdf + this.vente4save.getMontantCdf());
                            trzr.setSoldeUsd(balusd + this.vente4save.getMontantUsd());
                            this.svincss = TraisorerieDelegate.updateTraisorerie(trzr);
                        }
                    }
                    System.out.println("SERVICE TX SAVED " + (this.svincss != null ? this.svincss.getSoldeUsd() : "N/A"));

                    if (this.chbx_print_receipt.isSelected()) {
                        if (this.chbx_print_thermal.isSelected()) {
                            this.print();
                        }
                        if (this.defaultPrinter != null) {
                            // Fetch fresh items from DB to ensure all saved ligne_ventes
                            // (including lot-split sub-lines) are included in the receipt.
                            List<LigneVente> printItems = LigneVenteDelegate.findByReference(this.vente4save.getUid());
                            if (printItems.isEmpty()) {
                                printItems = this.venteItems; // fallback to in-memory if DB fetch fails
                            }
                            for (int i = 0; i < this.copies; ++i) {
                                System.out.println("Printing on thermal... " + i);
                                double paid = this.maker.isUsd() ? this.toUsd() : this.toCdf();
                                Client cl = this.vente4save.getClientId();
                                System.out.println("Printing...");
                                this.printReceipt(this.defaultPrinter.getName(), this.entrepName,
                                        this.rccm, this.vente4save.getReference(), printItems, paid,
                                        cl.getNomClient(), cl.getPhone(), this.maker.getMainCurrency(), this.taux2change);
                            }
                        }
                    }
                    Executors.newCachedThreadPool().submit(() -> {
                        if (this.svincss != null) {
                            boolean savecsh = this.saveCashByHttp(this.svincss);
                            System.out.println("Tresorerie http saved is " + savecsh);
                        }
                    });
                }
            } catch (Exception ex) {
                SyncLogger.getInstance().log(ex, "PaymentController.saveVente");
                Logger.getLogger(PaymentController.class.getName()).log(Level.SEVERE, "Save error", ex);
                Platform.runLater(() -> {
                    MainUI.notify(null, "Erreur", "Erreur lors de l'enregistrement: " + ex.getMessage(), 4L, "error");
                });
                return;
            }
            Platform.runLater(() -> {
                PosController.getInstance().clearCart(null);
                if (PosController.getInstance().savedCarts != null) {
                    PosController.getInstance().savedCarts.removeIf(v -> java.util.Objects.equals(v.getUid(), this.vente4save.getUid()));
                }
                PosController.getInstance().choosenVente = null;
                PosController.getInstance().updateStockForSoldArticles(new ArrayList<>(this.venteItems));
                this.venteItems.clear();
                MainUI.notify(null, "Info", "Vente enregistree avec succes", 4L, "info");
                close(null);
            });
            this.cdl.countDown();
            this.tryToSaveSale(this.svincss == null ? null : this.svincss.getUid(), this.choosenComptTr, this.client, this.vente4save, this.vente4save.getLigneVenteList());
        });
    }

    private void tryToSaveSale(String transaction, CompteTresor ct, Client client, Vente vente, List<LigneVente> lignes) {
        Executors.newCachedThreadPool().submit(() -> {
            if (!Util.isInternetAndBaseApiReachable()) {
                return;
            }
            try {
                this.cdl.await();
            } catch (InterruptedException interruptedException) {
                SyncLogger.getInstance().log(interruptedException, "PaymentController.tryToSaveSale");
            }

            try {
                SyncRetryHandler.retryVoid("Vente", String.valueOf(vente.getUid()), () -> {
                    vente.setClientId(client);
                    System.out.println("Client phone : " + client.getPhone());
                    Response<Vente> rep = saveVenteByHttp(vente, client, ct, transaction, lignes);
                    if (rep == null) {
                        System.out.println("Reponse save vente by http est NULL");
                        throw new Exception("Réponse null");
                    }
                    int reponse = rep.code();
                    System.out.println("Reponse http code - de vente " + reponse);
                    switch (reponse) {
                        case 460 -> {
                            // Produit manquant — le serveur a renvoyé {"missingUid":"prod-xxx","missingType":"PRODUIT"}
                            SyncErrorResponse err = parseErrorBody(rep);
                            String note460 = err != null ? err.getMessage() : null;
                            System.out.println("T3 Produit manquant 460 missingUid=" + (err != null ? err.getMissingUid() : null)
                                    + " missingType=" + (err != null ? err.getMissingType() : null));
                            if (note460 != null && !note460.isBlank()) Platform.runLater(() -> MainUI.notify(null, "Serveur 460", note460, 4L, "warning"));
                            if (!heal(kazisafe, err)) {
                                // produit introuvable — fallback : pousse tous les produits de la vente
                                healProduitsOf(lignes);
                            }
                        }
                        case 461 -> {
                            // Mesure manquante — contient missingUid (mesure) + produitUid
                            SyncErrorResponse err = parseErrorBody(rep);
                            String note461 = err != null ? err.getMessage() : null;
                            System.out.println("T3 Mesure manquante 461 missingUid=" + (err != null ? err.getMissingUid() : null)
                                    + " produitUid=" + (err != null ? err.getProduitUid() : null));
                            if (note461 != null && !note461.isBlank()) Platform.runLater(() -> MainUI.notify(null, "Serveur 461", note461, 4L, "warning"));
                            if (!heal(kazisafe, err)) {
                                // fallback : pousse tous les produits/mesures de la vente
                                healProduitsOf(lignes);
                            }
                        }
                        case 417 -> {
                            // Client non synchronise — body contient missingUid (uid du client)
                            SyncErrorResponse err = parseErrorBody(rep);
                            if (err != null && (err.getMissingUid() == null || err.getMissingUid().isBlank())
                                    && client != null) {
                                err.setMissingUid(client.getUid());
                            }
                            String note417 = err != null ? err.getMessage() : null;
                            System.out.println("T3 Client 417 missingUid=" + (err != null ? err.getMissingUid() : null) + " phone=" + client.getPhone());
                            if (note417 != null && !note417.isBlank()) Platform.runLater(() -> MainUI.notify(null, "Serveur 417", note417, 4L, "warning"));
                            boolean healed417 = heal(kazisafe, err);
                            if (!healed417 && client != null) {
                                healed417 = MissingParentHealer.getInstance().healClientEntity(kazisafe, client);
                            }
                            System.out.println("Client " + (err != null ? err.getMissingUid() : "?") + " enregistre : " + (healed417 ? "OK" : "echec"));
                        }
                        case 412 -> {
                            // CompteTresor non synchronise — body contient missingUid
                            SyncErrorResponse err = parseErrorBody(rep);
                            if (err != null && (err.getMissingUid() == null || err.getMissingUid().isBlank())
                                    && ct != null) {
                                err.setMissingUid(ct.getUid());
                            }
                            String note412 = err != null ? err.getMessage() : null;
                            System.out.println("T3 Compte Tresor 412 missingUid=" + (err != null ? err.getMissingUid() : null));
                            if (note412 != null && !note412.isBlank()) Platform.runLater(() -> MainUI.notify(null, "Serveur 412", note412, 4L, "warning"));
                            boolean healed412 = heal(kazisafe, err);
                            if (!healed412 && ct != null) {
                                healed412 = MissingParentHealer.getInstance().healCompteTresorEntity(kazisafe, ct);
                            }
                            System.out.println("CompteTresor " + (err != null ? err.getMissingUid() : "?") + " repousse : " + (healed412 ? "OK" : "echec"));
                        }
                        case 400 -> {
                            // Fallback legacy : produit non trouve sans code 460 — pousse tous les produits
                            SyncErrorResponse err = parseErrorBody(rep);
                            String msg400 = err != null ? err.getMessage() : null;
                            String finalMsg400 = msg400;
                            if (finalMsg400 != null && !finalMsg400.isBlank()) Platform.runLater(() -> MainUI.notify(null, "Serveur 400", finalMsg400, 4L, "error"));
                            System.out.println("T3 Fallback 400 missingType=" + (err != null ? err.getMissingType() : "?") + " — pousse tous les produits");
                            healProduitsOf(lignes);
                        }
                        case 422 -> {
                            SyncErrorResponse err = parseErrorBody(rep);
                            String msg422 = err != null ? err.getMessage() : null;
                            if (msg422 == null) msg422 = "Liste de lignes vide — données corrompues";
                            String finalMsg422 = msg422;
                            Platform.runLater(() -> MainUI.notify(null, "Serveur 422", finalMsg422, 5L, "error"));
                            System.out.println("Serveur: liste de lignes vide (422) — abandon");
                            return;
                        }
                        case 403 -> {
                            SyncErrorResponse err = parseErrorBody(rep);
                            String msg403 = err != null ? err.getMessage() : null;
                            if (msg403 == null || msg403.isBlank()) msg403 = "Accès refusé (403) — permission CREATE_SALE/UPDATE_SALE ou tenant manquante. Contactez l'admin.";
                            String finalMsg403 = msg403;
                            System.out.println("Serveur: 403 Forbidden — abandon, pas de retry");
                            Platform.runLater(() -> MainUI.notify(null, "Serveur 403", finalMsg403, 6L, "error"));
                            return;
                        }
                        case 402 -> {
                            SyncErrorResponse err = parseErrorBody(rep);
                            String msg402 = err != null ? err.getMessage() : null;
                            if (msg402 == null) msg402 = "Votre abonnement est expire, veuillez le renouveler";
                            String finalMsg402 = msg402;
                            System.out.println("Serveur: abonnement expire (402) — abandon");
                            Platform.runLater(() -> MainUI.notify(null, "Serveur 402", finalMsg402, 5L, "error"));
                            return;
                        }
                        case 200 -> {
                            System.out.println("Vente enregistree au serveur avec succes");
                            return;
                        }
                        default -> {
                            SyncErrorResponse err = parseErrorBody(rep);
                            String msgDef = err != null ? err.getMessage() : null;
                            if (msgDef == null) msgDef = "Erreur serveur code " + reponse;
                            String finalMsgDef = msgDef;
                            Platform.runLater(() -> MainUI.notify(null, "Serveur " + reponse, finalMsgDef, 4L, "error"));
                            System.out.println("Reponse par defaut " + reponse);
                        }
                    }
                    throw new Exception("Vente non enregistrée, code=" + reponse);
                }, MAX_SALE_RETRY);
            } catch (Exception e) {
                SyncLogger.getInstance().log(e, "PaymentController.tryToSaveSale");
                String errMsg = rootCauseMessage(e);
                System.out.println("Erreur vente: " + errMsg);
                Platform.runLater(() -> MainUI.notify(null, "Synchronisation vente", errMsg, 5L, "error"));
            }
            Platform.runLater(() -> {
                if (dialogStage != null && dialogStage.isShowing()) {
                    dialogStage.close();
                }
            });
        });
    }

    private static String rootCauseMessage(Throwable t) {
        String msg = t == null ? null : t.getMessage();
        Throwable c = t;
        while (c != null && c.getCause() != null && !c.getCause().equals(c)) {
            c = c.getCause();
        }
        String root = c == null ? null : c.getMessage();
        if (root == null || root.trim().isEmpty()) {
            root = msg;
        }
        if (root == null || root.trim().isEmpty()) {
            root = "Erreur inconnue lors de la synchronisation";
        }
        return root.equals(msg) ? root : root + " (origine: " + msg + ")";
    }

    private void createPdfBill(Entreprise entrep, Vente vt, Client ff) {
        if (ff == null) {
            MainUI.notify(null, (String) "Erreur", (String) "Tu peux aussi preciser un client si besoin", (long) 3L, (String) "error");
            return;
        }
        try {
            PDDocument document = new PDDocument();
            PDPage fPage = new PDPage(PDRectangle.A4);
            document.addPage(fPage);
            int pageW = (int) PDRectangle.A4.getWidth();
            int pageH = (int) PDRectangle.A4.getHeight();
            PDPageContentStream contentStream = new PDPageContentStream(document, fPage);
            PDFUtils pdf = new PDFUtils(document, contentStream);
            PDType1Font hnormal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font hbold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            File f = FileUtils.pointFile((String) (entrep.getUid() + ".png"));
            if (!f.exists()) {
                InputStream is = MainuiController.class.getResourceAsStream("/icons/gallery.png");
                f = FileUtils.streamTofile((InputStream) is);
            }
            Color endeleya = new Color(68, 206, 245);
            Color egray = new Color(218, 218, 219);
            PDImageXObject logo = PDImageXObject.createFromFile((String) f.getPath(), (PDDocument) document);
            contentStream.drawImage(logo, (float) (pageW - 114), (float) (pageH - 114), 84.0f, 84.0f);
            pdf.addTextLine("Facture", 25, pageH - 98, (PDFont) hbold, 40.0f, Color.DARK_GRAY);
            contentStream.setStrokingColor(endeleya);
            contentStream.setLineWidth(2.0f);
            contentStream.moveTo(25.0f, 700.0f);
            contentStream.lineTo((float) (pageW - 25), 700.0f);
            contentStream.stroke();
            pdf.addTextLine(entrep.getNomEntreprise(), 25, pageH - 180, (PDFont) hnormal, 18.0f, Color.BLACK);
            pdf.addTextLine(new String[]{"Adresse : " + entrep.getAdresse(), "RCCM : " + entrep.getIdentification(), entrep.getIdNat() == null ? "" : "ID-NAT : " + entrep.getIdNat(), entrep.getNumeroImpot() == null ? "" : "NIF : " + entrep.getNumeroImpot()}, 15.0f, 25, pageH - 192, (PDFont) hnormal, 14.0f, Color.BLACK);
            String idf = ff.getPhone();
            pdf.addTextLine(ff.getNomClient(), (int) ((float) pageW - hnormal.getStringWidth(idf == null ? "Adresse : " + ff.getAdresse() : "Tel : " + idf) / 1000.0f * 15.0f - 92.0f), pageH - 180, (PDFont) hnormal, 18.0f, Color.BLACK);
            pdf.addTextLine(new String[]{"Adresse : " + ff.getAdresse(), idf == null ? "" : "RCCM : " + idf, "Tel : " + ff.getPhone()}, 15.0f, (int) ((float) pageW - hnormal.getStringWidth(idf == null ? "Adresse : " + ff.getAdresse() : "RCCM : " + idf) / 1000.0f * 15.0f - 92.0f), pageH - 192, (PDFont) hnormal, 14.0f, Color.BLACK);
            String date = "Date : " + String.valueOf(LocalDateTime.now());
            pdf.addTextLine(new String[]{date, "Facture N# : " + vt.getReference()}, 15.0f, (int) ((float) pageW - hnormal.getStringWidth(date) / 1000.0f * 15.0f - 32.0f), pageH - 260, (PDFont) hnormal, 14.0f, Color.BLACK);
            int[] table = new int[]{55, 100, 230, 65, 90};
            pdf.addTable(table, 30, 25, pageH - 400);
            pdf.setFont((PDFont) hnormal, 11.0f, Color.WHITE);
            pdf.setRightAlignedColumns(new int[]{0, 2});
            pdf.addCell("N#", endeleya);
            pdf.addCell("Quantit\u00e9", endeleya);
            pdf.addCell("D\u00e9signation", endeleya);
            pdf.addCell("P.U.", endeleya);
            pdf.addCell("P. total", endeleya);
            pdf.setFont((PDFont) hnormal, 10.0f, Color.BLACK);
            contentStream.setFont((PDFont) hnormal, 10.0f);
            // Meme source de donnees que le ticket thermique : la base contient
            // les sous-lignes de decoupe par lot que buildSaleParts() a ajoutees
            // et qui ne sont jamais revenues dans this.venteItems. Sans cette
            // relecture, le PDF manquait des lignes et son total ne correspondait
            // pas a celui du ticket.
            List<LigneVente> pdfItems = LigneVenteDelegate.findByReference(vt.getUid());
            if (pdfItems == null || pdfItems.isEmpty()) {
                pdfItems = this.venteItems;
            }
            // Regroupement identique au ticket thermique : une seule ligne par
            // produit, les lots interpelles restent traces dans le journal.
            final List<ReceiptLine> lignes = mergeReceiptLines(pdfItems);
            String currency = CurrencyConverter.normalize(this.maker != null
                    ? this.maker.getMainCurrency() : this.pref.get("mainCur", "USD"));
            boolean isUSD = CurrencyConverter.USD.equals(currency);
            DecimalFormat moneyFormat = isUSD ? new DecimalFormat("0.00") : new DecimalFormat("#,##0.00");
            StringBuilder pdfJournal = new StringBuilder();
            pdfJournal.append("===== Debut impression facture PDF =====\n");
            pdfJournal.append("Facture       : ").append(vt.getReference()).append('\n');
            pdfJournal.append("Client        : ").append(ff.getNomClient()).append('\n');
            pdfJournal.append("Devise        : ").append(currency).append('\n');
            pdfJournal.append("Lignes        : ").append(pdfItems == null ? 0 : pdfItems.size())
                    .append(" sous-ligne(s) -> ").append(lignes.size()).append(" ligne(s) sur le PDF\n");

            final PDFUtils[] pdfRef = {pdf};
            final PDPageContentStream[] csRef = {contentStream};
            Runnable openTotalsPage = () -> {
                try {
                    csRef[0].close();
                } catch (IOException e) {
                    SyncLogger.getInstance().log(e, "PaymentController.createPdfBill");
                }
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try {
                    csRef[0] = new PDPageContentStream(document, page);
                } catch (IOException e) {
                    SyncLogger.getInstance().log(e, "PaymentController.createPdfBill");
                    return;
                }
                pdfRef[0] = new PDFUtils(document, csRef[0]);
                int[] tablex = new int[]{55, 230, 100, 65, 90};
                pdfRef[0].addTable(tablex, 30, 25, pageH - 68);
                pdfRef[0].setFont((PDFont) hnormal, 10.0f, Color.BLACK);
                pdfRef[0].setRightAlignedColumns(new int[]{2, 3, 4});
                try {
                    csRef[0].setFont((PDFont) hnormal, 10.0f);
                } catch (IOException e) {
                    SyncLogger.getInstance().log(e, "PaymentController.createPdfBill");
                }
            };

            int i = 0;
            int rowsOnPage = 0;
            final int rowsPerPage = 26;
            final int rowsOnFirstPage = 14;
            double somme = 0.0;
            for (ReceiptLine rupture : lignes) {
                // Saut de page : la premiere page est plus courte car elle
                // partage l'espace avec l'en-tete. Aucune ligne n'est sautee.
                if (rowsOnPage >= (i == 0 ? rowsOnFirstPage : rowsPerPage - 1)) {
                    openTotalsPage.run();
                    rowsOnPage = 0;
                }
                rowsOnPage++;
                i++;
                Produit x = rupture.productId;
                String mesDesc = rupture.mesureId != null ? rupture.mesureId.getDescription() : "";
                String productName = x != null
                    ? x.getNomProduit() + " " + (x.getMarque() == null ? "" : x.getMarque()) + " " + (x.getModele() == null ? "" : x.getModele()) + " " + (x.getTaille() == null ? "" : x.getTaille()) + " " + (x.getCouleur() == null ? "" : x.getCouleur())
                    : "Produit inconnu";
                double unitPrice = rupture.prixUnit != null
                        ? CurrencyConverter.priceFromStorageUsd(rupture.prixUnit) : 0.0;
                double stot = CurrencyConverter.convert(
                        CurrencyConverter.legacyUsdFromStorage(rupture.montantUsd, rupture.montantCdf),
                        CurrencyConverter.USD, currency);
                somme += stot;
                String qtyCell = rupture.quantite + " " + mesDesc;
                String puCell = moneyFormat.format(unitPrice);
                String totalCell = moneyFormat.format(stot);
                pdfRef[0].setRightAlignedColumns(new int[]{2, 3, 4});
                pdfRef[0].addCell(i + ".", egray);
                pdfRef[0].addCell(qtyCell, egray);
                pdfRef[0].addCell(productName, egray);
                pdfRef[0].addCell(puCell, egray);
                pdfRef[0].addCell(totalCell + " " + currency, egray);
                pdfJournal.append(i).append(". ").append(qtyCell).append(" | ").append(productName)
                        .append(" | PU ").append(puCell).append(" | PT ").append(totalCell)
                        .append(' ').append(currency);
                if (rupture.parts() > 1) {
                    pdfJournal.append("   [regroupe ").append(rupture.parts()).append(" lots : ")
                            .append(String.join(", ", rupture.lots)).append(']');
                }
                pdfJournal.append('\n');
            }
            if (i == 0 || rowsOnPage >= rowsPerPage - 1) {
                openTotalsPage.run();
            }
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("", null);
            pdfRef[0].addCell("Total", egray);
            pdfRef[0].addCell("", egray);
            pdfRef[0].addCell(moneyFormat.format(somme) + " " + currency, egray);
            pdfJournal.append("TOTAL : ").append(moneyFormat.format(somme)).append(' ').append(currency).append('\n');
            pdfJournal.append("===== Fin impression facture PDF =====");
            SyncLogger.getInstance().logMessage("PaymentController.createPdfBill", pdfJournal.toString());
            csRef[0].close();
            File bcmd = FileUtils.pointFile((String) (System.currentTimeMillis() + ".pdf"));
            document.save(bcmd);
            document.close();
            new Thread(() -> {
                try {
                    Desktop.getDesktop().open(bcmd);
                } catch (IOException ex) {
                    SyncLogger.getInstance().log(ex, "PaymentController.createPdfBill");
                    Logger.getLogger(PosController.class.getName()).log(Level.SEVERE, null, ex);
                }
            }).start();
        } catch (IOException ex) {
            SyncLogger.getInstance().log(ex, "PaymentController.createPdfBill");
            Logger.getLogger(PosController.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    @FXML
    private void close(Event evt) {
        if (dialogStage != null && dialogStage.isShowing()) {
            dialogStage.close();
        } else if (evt != null && evt.getSource() instanceof Node) {
            try {
                Stage st = (Stage) ((Node) evt.getSource()).getScene().getWindow();
                if (st != null) {
                    st.close();
                }
            } catch (Exception ignored) {
                SyncLogger.getInstance().log(ignored, "PaymentController.close");
            }
        }
        if (!saleSaveSubmitted) {
            PosController.getInstance().choosenVente = null;
        }
    }

    @FXML
    private void onHoverHome(MouseEvent event) {
        ImageView img = (ImageView) event.getSource();
        MainUI.setShadowEffect((Node) img);
    }

    @FXML
    private void onOutHome(MouseEvent event) {
        ImageView img = (ImageView) event.getSource();
        MainUI.removeShaddowEffect((Node) img);
    }

    private LigneVente[] ligneVenteToArray(List<LigneVente> lvx) {
        LigneVente[] lx = new LigneVente[lvx.size()];
        for (int y = 0; y < lvx.size(); ++y) {
            LigneVente lv;
            lx[y] = lv = lvx.get(y);
        }
        return lx;
    }

    @FXML
    private void onRefreshAcounts(MouseEvent evt) {
        this.comptes.addAll((Collection) CompteTresorDelegate.findCompteTresors());
    }

    private boolean saveClientByHttp(Client clt) throws IOException {
        if (!Util.isInternetAndBaseApiReachable()) {
            return false;
        }
        return this.venteSync.pushClient(this.kazisafe, clt);
    }

    private boolean saveCashByHttp(Traisorerie tr) {
        try {
            if (!Util.isInternetAndBaseApiReachable()) {
                return false;
            }
            return this.venteSync.pushTraisorerie(this.kazisafe, tr);
        } catch (IOException ex) {
            SyncLogger.getInstance().log(ex, "PaymentController.saveCashByHttp");
            return false;
        }
    }

    private Response<Vente> saveVenteByHttp(Vente vente, Client client, CompteTresor tresor, String transaction, List<LigneVente> venteItems) throws IOException {
        if (this.kazisafe == null || vente == null) {
            return null;
        }
        String txid = transaction != null && !transaction.isBlank()
                ? transaction : UUID.randomUUID().toString();
        Vente slim = slimVente(vente, tresor);
        slim.setClientId(client);
        List<LigneVente> slimLignes = new ArrayList<>();
        for (LigneVente lv : venteItems) {
            if (lv.getProductId() == null || lv.getProductId().getUid() == null
                    || lv.getMesureId() == null || lv.getMesureId().getUid() == null) {
                System.out.println("Ligne ignoree (produit/mesure manquant) : " + lv.getUid());
                continue;
            }
            slimLignes.add(slimLigne(lv, client));
        }
        return this.venteSync.pushSale(this.kazisafe, slim, txid, slimLignes);
    }

    private Vente slimVente(Vente source, CompteTresor tresor) {
        Vente copy = new Vente(source.getUid());
        copy.setReference(source.getReference());
        copy.setLibelle(source.getLibelle());
        copy.setObservation(source.getObservation());
        copy.setDateVente(source.getDateVente());
        copy.setMontantUsd(source.getMontantUsd());
        copy.setMontantCdf(source.getMontantCdf());
        copy.setMontantDette(source.getMontantDette());
        copy.setDeviseDette(source.getDeviseDette());
        copy.setEcheance(source.getEcheance());
        copy.setLatitude(source.getLatitude());
        copy.setLongitude(source.getLongitude());
        copy.setRegion(source.getRegion());
        if (tresor == null && !Constants.PAYEMENT_CREDIT.equals(source.getPayment())) {
            copy.setPayment(Constants.PAYEMENT_CREDIT);
        } else {
            copy.setPayment(source.getPayment());
        }
        return copy;
    }

    private LigneVente slimLigne(LigneVente source, Client client) {
        LigneVente copy = new LigneVente(source.getUid());
        String cli = source.getClientId();
        if (cli == null || cli.isBlank()) {
            cli = client != null && client.getPhone() != null ? client.getPhone() : "-";
        }
        copy.setClientId(cli);
        copy.setQuantite(source.getQuantite());
        copy.setMontantUsd(source.getMontantUsd());
        copy.setMontantCdf(source.getMontantCdf());
        copy.setPrixUnit(source.getPrixUnit());
        copy.setCoutAchat(source.getCoutAchat());
        copy.setNumlot(source.getNumlot());
        copy.setProductId(new Produit(source.getProductId().getUid()));
        copy.setMesureId(new Mesure(source.getMesureId().getUid()));
        copy.setReference(new Vente(this.vente4save.getUid()));
        return copy;
    }

    private List<SaleItemHelper> toSaleItemHelper(List<LigneVente> lvs) {
        ArrayList<SaleItemHelper> result = new ArrayList<>();
        for (LigneVente lv : lvs) {
            SaleItemHelper sih = new SaleItemHelper();
            sih.setClientId(lv.getClientId());
            sih.setMesureId(lv.getMesureId().getUid());
            sih.setMontantCdf(lv.getMontantCdf());
            sih.setMontantUsd(lv.getMontantUsd());
            sih.setNumlot(lv.getNumlot());
            sih.setProductId(lv.getProductId().getUid());
            sih.setQuantite(lv.getQuantite());
            sih.setSalePrice(lv.getPrixUnit());
            sih.setUid(lv.getUid());
            sih.setVenteId(lv.getReference().getUid());
            result.add(sih);
        }
        return result;
    }

    /**
     * Parse le body d'erreur HTTP en SyncErrorResponse structure (une seule
     * lecture du errorBody). Renvoie null si corps illisible (retry simple).
     */
    private SyncErrorResponse parseErrorBody(Response<?> rep) {
        try {
            String body = rep.errorBody() != null ? rep.errorBody().string() : "";
            SyncLogger.getInstance().logMessage("PaymentController.parseErrorBody",
                    "http " + rep.code() + " body=" + body);
            return UpsyncErrorParser.parse(body);
        } catch (IOException e) {
            SyncLogger.getInstance().log(e, "PaymentController.parseErrorBody");
            return null;
        }
    }

    private boolean heal(Kazisafe kazisafe, SyncErrorResponse err) {
        try {
            return err != null && MissingParentHealer.getInstance().heal(kazisafe, err);
        } catch (Exception e) {
            SyncLogger.getInstance().log(e, "PaymentController.heal");
            return false;
        }
    }

    private void healProduitsOf(List<LigneVente> lignes) {
        MissingParentHealer healer = MissingParentHealer.getInstance();
        for (LigneVente ligne : lignes) {
            if (ligne.getProductId() == null || ligne.getProductId().getUid() == null) {
                continue;
            }
            SyncErrorResponse err = new SyncErrorResponse();
            err.setMissingType("PRODUIT");
            err.setMissingUid(ligne.getProductId().getUid());
            try {
                healer.heal(this.kazisafe, err);
            } catch (Exception e) {
                SyncLogger.getInstance().log(e, "PaymentController.healProduitsOf");
            }
        }
    }

    @FXML
    public void onBluetoothSearch() {
        if (!this.chbx_bt_search.isSelected()) {
            this.pgi_bt_search.setVisible(false);
            this.lbl_bt_count.setVisible(false);
            return;
        }
        // Sur un poste sans adaptateur ou sans pile JSR-82 on ne lance rien :
        // la recherche Bluetooth doit rester inoperante sur ces machines et ne
        // jamais bloquer l'interface.
        if (!BluetoothPrinterManager.isSupported()) {
            this.pgi_bt_search.setVisible(false);
            this.lbl_bt_count.setVisible(true);
            this.lbl_bt_count.setText("Bluetooth non disponible");
            this.chbx_bt_search.setSelected(false);
            return;
        }
        this.pgi_bt_search.setVisible(true);
        this.lbl_bt_count.setVisible(true);
        this.lbl_bt_count.setText("Recherche...");
        CompletableFuture.runAsync(() -> {
            try {
                List<RemoteDevice> devices = BluetoothPrinterManager.findPrinters();
                int count = 0;
                for (RemoteDevice device : devices) {
                    try {
                        String name = device.getFriendlyName(false);
                        String url = BluetoothPrinterManager.getServiceUrl((RemoteDevice) device);
                        if (url == null) {
                            continue;
                        }
                        BluetoothPrintService bts = new BluetoothPrintService(name, url);
                        PrintServiceLookup.registerService((PrintService) bts);
                        int currentCount = ++count;
                        Platform.runLater(() -> {
                            ObservableSet osp = Printer.getAllPrinters();
                            this.cbx_printers.setItems(this.setToList((ObservableSet<Printer>) osp));
                            this.lbl_bt_count.setText(currentCount + " trouvé(s)");
                        });
                    } catch (IOException | InterruptedException e) {
                        SyncLogger.getInstance().log(e, "PaymentController.onBluetoothSearch");
                        System.err.println("Error discovering device: " + e.getMessage());
                    }
                }
                int finalCount = count;
                Platform.runLater(() -> {
                    this.pgi_bt_search.setVisible(false);
                    this.lbl_bt_count.setText(finalCount + " trouvé(s)");
                    this.chbx_bt_search.setSelected(false);
                });
            } catch (Exception e) {
                SyncLogger.getInstance().log(e, "PaymentController.onBluetoothSearch");
                Platform.runLater(() -> {
                    this.pgi_bt_search.setVisible(false);
                    this.lbl_bt_count.setText("Erreur: " + e.getMessage());
                    this.chbx_bt_search.setSelected(false);
                });
            }
        });
    }

    /**
     * Alimente la liste des imprimantes proposees dans l'ecran de paiement.
     *
     * <p>La detection des ports serie (SerialPrinterManager / jSerialComm) est
     * volontairement inactive : sur Windows 10 elle bloquait l'ouverture de
     * l'ecran de paiement pendant l'initialisation. Seule la liste JavaFX des
     * imprimantes, qui fonctionne sur toutes les machines, est alimentee.
     * Pour la reactiver plus tard, isoler findSerialPrinters() dans un Executor
     * hors du thread JavaFX avec un delai maximum, jamais dans ce methode.
     */
    public void refreshSerialPrinters() {
        try {
            ObservableSet<Printer> osp = Printer.getAllPrinters();
            this.cbx_printers.setItems(this.setToList((ObservableSet<Printer>) osp));
        } catch (Exception e) {
            SyncLogger.getInstance().log(e, "PaymentController.refreshSerialPrinters");
            System.err.println("Error discovering serial ports: " + e.getMessage());
        }
    }

    public void printBillViaBluetooth() {
        if (this.defaultPrinter != null && this.defaultPrinter.getName().startsWith("BT:")) {
            if (this.txt_print_status != null) {
                this.txt_print_status.setText("Printing via BT...");
            }
            // Fetch fresh items from DB so all ligne_ventes are printed.
            List<LigneVente> btItems = LigneVenteDelegate.findByReference(this.vente4save.getUid());
            if (btItems.isEmpty()) btItems = this.venteItems;
            String clientName = (this.client != null && this.client.getNomClient() != null)
                    ? this.client.getNomClient()
                    : (this.cliname.getText().isBlank() ? "Anonyme" : this.cliname.getText());
            String clientPhone = (this.client != null && this.client.getPhone() != null)
                    ? this.client.getPhone() : this.tf_phone_client.getText();
            this.printReceipt(this.defaultPrinter.getName(), this.entrepName, this.rccm,
                    this.vente4save.getReference(), btItems, this.ff + this.fd,
                    clientName, clientPhone, this.maker.getMainCurrency(), this.taux2change);
        }
    }

    public void printBillViaSerial() {
        if (this.defaultPrinter != null && this.defaultPrinter.getName().startsWith("COM:")) {
            if (this.txt_print_status != null) {
                this.txt_print_status.setText("Printing via Serial...");
            }
            // Fetch fresh items from DB so all ligne_ventes are printed.
            List<LigneVente> serialItems = LigneVenteDelegate.findByReference(this.vente4save.getUid());
            if (serialItems.isEmpty()) serialItems = this.venteItems;
            String clientName = (this.client != null && this.client.getNomClient() != null)
                    ? this.client.getNomClient()
                    : (this.cliname.getText().isBlank() ? "Anonyme" : this.cliname.getText());
            String clientPhone = (this.client != null && this.client.getPhone() != null)
                    ? this.client.getPhone() : this.tf_phone_client.getText();
            this.printReceipt(this.defaultPrinter.getName(), this.entrepName, this.rccm,
                    this.vente4save.getReference(), serialItems, this.ff + this.fd,
                    clientName, clientPhone, this.maker.getMainCurrency(), this.taux2change);
        }
    }

    private void buildSaleParts(LigneVente ligneVente, Vente vente, String dev, Map<String, Double> lotAvailablePiecesCache, List<LigneVente> saleParts, List<SaleAgregate> saleMetrics) {
        String meth = this.pref.get("meth", "fifo");
        Produit prod = ligneVente.getProductId();
        Mesure mes = ligneVente.getMesureId();
        double factor = (mes != null && mes.getQuantContenu() != null && mes.getQuantContenu() > 0) ? mes.getQuantContenu() : 1.0;

        // On travaille en pièces (unité de base) pour les calculs de stock
        double requestedPieces = ligneVente.getQuantite() * factor;
        double remainingPieces = requestedPieces;
        String priorityLot = ligneVente.getNumlot();

        // 1. Priorité au lot venant avec la ligne (si reSplittnseigné et a du stock)
        if (priorityLot != null && !priorityLot.isBlank()) {
            Available availablePieces = getAvailablePiecesForLot(prod, priorityLot, lotAvailablePiecesCache);
            if (availablePieces.availablePiece() > 0) {
                double takePieces = Math.min(remainingPieces, availablePieces.availablePiece());
                recordSplittedPart(ligneVente, availablePieces.coutAchat(), vente, priorityLot, takePieces / factor, dev, saleParts, saleMetrics);
                consumeFromLotCache(prod, priorityLot, takePieces, lotAvailablePiecesCache);
                remainingPieces -= takePieces;
            }
        }

        // 2. Parcourir les autres lots si nécessaire
        if (remainingPieces > 0) {
            List<Recquisition> orderedLotsEntries = switch (meth) {
                case "ppps" ->
                    RecquisitionDelegate.toFefoOrdering(prod.getUid(), region);
                case "fifo" ->
                    RecquisitionDelegate.toFifoOrdering(prod.getUid(), region);
                case "lifo" ->
                    RecquisitionDelegate.toLifoOrdering(prod.getUid(), region);
                default ->
                    RecquisitionDelegate.toFifoOrdering(prod.getUid(), region);
            };

            List<String> distinctOtherLots = orderedLotsEntries.stream()
                    .map(Recquisition::getNumlot)
                    .filter(l -> l != null && !l.equals(priorityLot))
                    .distinct()
                    .collect(Collectors.toList());

            for (String lot : distinctOtherLots) {
                if (remainingPieces <= 0) {
                    break;
                }
                Available availablePieces = getAvailablePiecesForLot(prod, lot, lotAvailablePiecesCache);
                if (availablePieces.availablePiece() > 0) {
                    double takePieces = Math.min(remainingPieces, availablePieces.availablePiece());
                    recordSplittedPart(ligneVente, availablePieces.coutAchat(), vente, lot, takePieces / factor, dev, saleParts, saleMetrics);
                    consumeFromLotCache(prod, lot, takePieces, lotAvailablePiecesCache);
                    remainingPieces -= takePieces;
                }
            }

            // Fallback pour la quantité restante
            if (remainingPieces > 0) {
                String fallbackLot = (priorityLot != null && !priorityLot.isBlank())
                        ? priorityLot : "INCONNU";
                double caByPiece = ligneVente.getCoutAchat() / factor;
                recordSplittedPart(ligneVente, caByPiece, vente, fallbackLot, remainingPieces / factor, dev, saleParts, saleMetrics);
            }
        }
//    
    }

    private String lotCacheKey(Produit produit, String lot) {
        String p = (produit == null || produit.getUid() == null) ? "UNKNOWN_PROD" : produit.getUid();
        String l = (lot == null || lot.isBlank()) ? "INCONNU" : lot;
        return p + "::" + l;
    }

    private Available getAvailablePiecesForLot(Produit produit, String lot, Map<String, Double> lotAvailablePiecesCache) {
        data.StockAgregate sa = delegates.RepportDelegate.findCurrentStock(produit,
                lot, LocalDate.now(),
                LocalDate.now(), region);
        String key = lotCacheKey(produit, lot);
        Double cached = lotAvailablePiecesCache.get(key);
        if (cached != null) {
            return new Available(Math.max(0, cached), sa.getCoutAchat());
        }
        double availablePieces = (sa == null || sa.getFinalQuantity() < 0) ? 0 : sa.getFinalQuantity();
        lotAvailablePiecesCache.put(key, availablePieces);
        return new Available(availablePieces, sa==null?0:sa.getCoutAchat());
    }

    private record Available(double availablePiece, double coutAchat) {

    }

    private void consumeFromLotCache(Produit produit, String lot, double consumedPieces, Map<String, Double> lotAvailablePiecesCache) {
        String key = lotCacheKey(produit, lot);
        double current = lotAvailablePiecesCache.getOrDefault(key, 0.0);
        double remaining = Math.max(0, current - consumedPieces);
        lotAvailablePiecesCache.put(key, remaining);
        String productName = (produit != null) ? produit.getNomProduit() : "PRODUIT";
        String lotLabel = (lot == null || lot.isBlank()) ? "INCONNU" : lot;
        System.out.println("Stock restant lot " + lotLabel + " (" + productName + ") = " + remaining + " pieces");
    }

    private void recordSplittedPart(LigneVente original, double coutAchat, Vente vente, String lot, double qty, String dev, List<LigneVente> saleParts, List<SaleAgregate> saleMetrics) {
        LigneVente part = new LigneVente();
        part.setUid(DataId.generateLong());
        // Utiliser des références minimales (id uniquement) évite de propager
        // un graphe d'objets complet lors du persist/merge de la ligne de vente.
        Produit productRef = new Produit(original.getProductId().getUid());
        Mesure mesureRef = new Mesure(original.getMesureId().getUid());
        Vente venteRef = new Vente(vente.getUid());
        part.setProductId(productRef);
        part.setMesureId(mesureRef);
        part.setPrixUnit(original.getPrixUnit());
        part.setQuantite(qty);
        part.setNumlot(lot);
        part.setClientId(this.client != null ? this.client.getPhone() : original.getClientId());
        part.setReference(venteRef);

        double ratio = original.getQuantite() > 0 ? (qty / original.getQuantite()) : 1.0;
        part.setMontantUsd(original.getMontantUsd() * ratio);
        part.setMontantCdf(original.getMontantCdf() * ratio);

        // Récupérer le coût d'achat pour ce lot
//        List<Recquisition> recs = RecquisitionDelegate.findRecquisitionByProduit(original.getProductId().getUid(), lot, region);
//        if (recs != null && !recs.isEmpty()) {
//            part.setCoutAchat(recs.get(0).getCoutAchat());
//        } else {
        part.setCoutAchat(coutAchat);
//        }
        saleParts.add(part);

        // Métrique de vente
        SaleAgregate sa = new SaleAgregate();
        sa.setUid(DataId.generate());
        if (original.getProductId().getCategoryId() != null) {
            sa.setCategoryId(new Category(original.getProductId().getCategoryId().getUid()));
        }
        sa.setProductId(productRef);
        sa.setCoutAchatTotal((part.getCoutAchat() == null ? 0.0 : part.getCoutAchat()) * part.getQuantite());
        sa.setDate(vente.getDateVente());
        sa.setMesureId(mesureRef);
        sa.setQuantite(part.getQuantite());
        sa.setRegion(this.region);
        double usdEquivalent = part.getMontantUsd() + part.getMontantCdf() / this.taux2change;
        sa.setTotalSaleUsd(usdEquivalent);
        saleMetrics.add(sa);
    }

}
