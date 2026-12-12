import UIKit
import AVFoundation
import PhotosUI
import AuthenticationServices
import CryptoKit
import FirebaseCore
import FirebaseMessaging
import FirebaseAILogic
import GoogleSignIn
import Shared

/// Kotlin ortak kodun Swift'ten istediği yerel işlemler (Shared.HostBridge).
final class HostBridgeImpl: NSObject, HostBridge {
    private var retained: [AnyObject] = []

    private func topController() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        var vc = scene?.keyWindow?.rootViewController
        while let presented = vc?.presentedViewController { vc = presented }
        return vc
    }

    private func onMain(_ block: @escaping () -> Void) {
        if Thread.isMainThread { block() } else { DispatchQueue.main.async(execute: block) }
    }

    // MARK: Fotoğraf seçici (yalnız seçilen fotoğraf okunur; tam galeri izni istenmez)

    func pickImage(onResult: @escaping (String?) -> Void) {
        onMain {
            var config = PHPickerConfiguration()
            config.filter = .images
            config.selectionLimit = 1
            let picker = PHPickerViewController(configuration: config)
            let delegate = PhotoPickerDelegate { [weak self] path in
                onResult(path)
                self?.retained.removeAll { $0 is PhotoPickerDelegate }
            }
            self.retained.append(delegate)
            picker.delegate = delegate
            self.topController()?.present(picker, animated: true)
        }
    }

    // MARK: Barkod / QR

    func scanBarcode(onResult: @escaping (String?, String?) -> Void) {
        let present = {
            let vc = BarcodeScannerController { raw, format in onResult(raw, format) }
            vc.modalPresentationStyle = .fullScreen
            self.topController()?.present(vc, animated: true)
        }
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: onMain(present)
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { granted in
                self.onMain { granted ? present() : onResult(nil, "denied") }
            }
        default: onMain { onResult(nil, "denied") }
        }
    }

    // MARK: Google ile giriş

    func googleSignIn(onResult: @escaping (String?, String?, String?) -> Void) {
        onMain {
            guard let clientID = FirebaseApp.app()?.options.clientID, !clientID.isEmpty else {
                onResult(nil, nil, "Google girişi bu sürümde yapılandırılmadı. Apple ile giriş ya da misafir modu kullanılabilir.")
                return
            }
            guard let presenter = self.topController() else { onResult(nil, nil, "no_window"); return }
            GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
            GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
                if let error = error as NSError? {
                    let cancelled = error.domain == kGIDSignInErrorDomain && error.code == GIDSignInError.canceled.rawValue
                    onResult(nil, nil, cancelled ? "cancelled" : error.localizedDescription)
                    return
                }
                guard let user = result?.user, let idToken = user.idToken?.tokenString else {
                    onResult(nil, nil, "no_token"); return
                }
                onResult(idToken, user.accessToken.tokenString, nil)
            }
        }
    }

    func googleSignOut() { GIDSignIn.sharedInstance.signOut() }

    // MARK: Apple ile giriş

    func appleSignIn(onResult: @escaping (String?, String?, String?, String?) -> Void) {
        onMain {
            let nonce = Self.randomNonce()
            let request = ASAuthorizationAppleIDProvider().createRequest()
            request.requestedScopes = [.fullName, .email]
            request.nonce = Self.sha256(nonce)
            let controller = ASAuthorizationController(authorizationRequests: [request])
            let delegate = AppleSignInDelegate(rawNonce: nonce, anchor: { [weak self] in
                self?.topController()?.view.window ?? ASPresentationAnchor()
            }) { [weak self] id, rawNonce, name, error in
                onResult(id, rawNonce, name, error)
                self?.retained.removeAll { $0 is AppleSignInDelegate }
            }
            self.retained.append(delegate)
            controller.delegate = delegate
            controller.presentationContextProvider = delegate
            controller.performRequests()
        }
    }

    private static func randomNonce(length: Int = 32) -> String {
        let charset = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        var result = ""
        var bytes = [UInt8](repeating: 0, count: length)
        _ = SecRandomCopyBytes(kSecRandomDefault, length, &bytes)
        for b in bytes { result.append(charset[Int(b) % charset.count]) }
        return result
    }

    private static func sha256(_ input: String) -> String {
        SHA256.hash(data: Data(input.utf8)).map { String(format: "%02x", $0) }.joined()
    }

    // MARK: Bildirim jetonu (FCM)

    func fcmToken(onResult: @escaping (String?) -> Void) {
        Messaging.messaging().token { token, _ in onResult(token) }
    }

    func deleteFcmToken() { Messaging.messaging().deleteToken { _ in } }

    // MARK: PDF (HTML → PDF, uygulamanın geçici klasörü)

    func renderPdf(html: String, fileName: String, onResult: @escaping (String?) -> Void) {
        onMain {
            let formatter = UIMarkupTextPrintFormatter(markupText: html)
            let renderer = UIPrintPageRenderer()
            renderer.addPrintFormatter(formatter, startingAtPageAt: 0)
            let page = CGRect(x: 0, y: 0, width: 595.2, height: 841.8) // A4
            renderer.setValue(page, forKey: "paperRect")
            renderer.setValue(page.insetBy(dx: 36, dy: 40), forKey: "printableRect")
            let data = NSMutableData()
            UIGraphicsBeginPDFContextToData(data, page, nil)
            for i in 0..<max(renderer.numberOfPages, 1) {
                UIGraphicsBeginPDFPage()
                renderer.drawPage(at: i, in: UIGraphicsGetPDFContextBounds())
            }
            UIGraphicsEndPDFContext()
            let dir = FileManager.default.temporaryDirectory.appendingPathComponent("reports", isDirectory: true)
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            let safe = fileName.replacingOccurrences(of: "/", with: "_")
            let url = dir.appendingPathComponent(safe)
            do {
                try data.write(to: url, options: [.atomic, .completeFileProtection])
                onResult(url.path)
            } catch {
                onResult(nil)
            }
        }
    }

    func shareFile(path: String, title: String, onResult: @escaping (KotlinBoolean) -> Void) {
        onMain {
            let url = URL(fileURLWithPath: path)
            guard let presenter = self.topController() else { onResult(KotlinBoolean(value: false)); return }
            let vc = UIActivityViewController(activityItems: [url], applicationActivities: nil)
            vc.popoverPresentationController?.sourceView = presenter.view
            vc.completionWithItemsHandler = { _, completed, _, _ in
                // Paylaşım sayfası kapanınca geçici rapor silinir.
                try? FileManager.default.removeItem(at: url)
                onResult(KotlinBoolean(value: completed))
            }
            presenter.present(vc, animated: true)
        }
    }

    // MARK: Yapay zekâ (Firebase AI Logic, Gemini Developer API)

    func aiGenerate(model: String, systemInstruction: String, roles: [String], texts: [String],
                    onResult: @escaping (String?, String?) -> Void) {
        Task {
            do {
                let ai = FirebaseAI.firebaseAI(backend: .googleAI())
                let generative = ai.generativeModel(modelName: model,
                                                    systemInstruction: ModelContent(role: "system", parts: systemInstruction))
                let history = zip(roles, texts).map { ModelContent(role: $0.0, parts: $0.1) }
                let response = try await generative.generateContent(history)
                let text = response.text ?? ""
                DispatchQueue.main.async { onResult(text, nil) }
            } catch {
                let msg = String(describing: error).lowercased()
                let code: String
                if msg.contains("resource_exhausted") || msg.contains("quota") || msg.contains("429") { code = "quota" }
                else if msg.contains("deadline") || msg.contains("timed out") { code = "timeout" }
                else if msg.contains("unavailable") || msg.contains("503") || msg.contains("overloaded") { code = "transient" }
                else if msg.contains("offline") || msg.contains("network") || msg.contains("internet") { code = "network" }
                else { code = "error" }
                DispatchQueue.main.async { onResult(nil, code) }
            }
        }
    }
}

// MARK: - Yardımcılar

private final class PhotoPickerDelegate: NSObject, PHPickerViewControllerDelegate {
    private let done: (String?) -> Void
    init(done: @escaping (String?) -> Void) { self.done = done }

    func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
        picker.dismiss(animated: true)
        guard let provider = results.first?.itemProvider, provider.canLoadObject(ofClass: UIImage.self) else {
            done(nil); return
        }
        provider.loadObject(ofClass: UIImage.self) { object, _ in
            var path: String?
            if let image = object as? UIImage, let data = Self.downscaled(image).jpegData(compressionQuality: 0.82) {
                let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
                    .appendingPathComponent("photos", isDirectory: true)
                try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
                let url = dir.appendingPathComponent(UUID().uuidString + ".jpg")
                if (try? data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])) != nil {
                    path = url.path
                }
            }
            DispatchQueue.main.async { self.done(path) }
        }
    }

    private static func downscaled(_ image: UIImage, maxSide: CGFloat = 1280) -> UIImage {
        let side = max(image.size.width, image.size.height)
        guard side > maxSide else { return image }
        let scale = maxSide / side
        let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        return UIGraphicsImageRenderer(size: size).image { _ in image.draw(in: CGRect(origin: .zero, size: size)) }
    }
}

private final class AppleSignInDelegate: NSObject, ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding {
    private let rawNonce: String
    private let anchor: () -> ASPresentationAnchor
    private let done: (String?, String?, String?, String?) -> Void

    init(rawNonce: String, anchor: @escaping () -> ASPresentationAnchor, done: @escaping (String?, String?, String?, String?) -> Void) {
        self.rawNonce = rawNonce
        self.anchor = anchor
        self.done = done
    }

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor { anchor() }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
              let tokenData = credential.identityToken, let token = String(data: tokenData, encoding: .utf8) else {
            done(nil, nil, nil, "no_token"); return
        }
        let name = credential.fullName.flatMap { PersonNameComponentsFormatter().string(from: $0) }
        done(token, rawNonce, (name?.isEmpty ?? true) ? nil : name, nil)
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        let cancelled = (error as? ASAuthorizationError)?.code == .canceled
        done(nil, nil, nil, cancelled ? "cancelled" : error.localizedDescription)
    }
}

/// Tam ekran kamera: EAN-13/8, UPC-E, QR, Data Matrix (GS1) ve Code 128 okur.
private final class BarcodeScannerController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    private let session = AVCaptureSession()
    private let done: (String?, String?) -> Void
    private var finished = false

    init(done: @escaping (String?, String?) -> Void) {
        self.done = done
        super.init(nibName: nil, bundle: nil)
    }
    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        guard let device = AVCaptureDevice.default(for: .video),
              let input = try? AVCaptureDeviceInput(device: device), session.canAddInput(input) else {
            finish(nil, "camera_unavailable"); return
        }
        session.addInput(input)
        let output = AVCaptureMetadataOutput()
        guard session.canAddOutput(output) else { finish(nil, "camera_unavailable"); return }
        session.addOutput(output)
        output.setMetadataObjectsDelegate(self, queue: .main)
        let wanted: [AVMetadataObject.ObjectType] = [.ean13, .ean8, .upce, .qr, .dataMatrix, .code128]
        output.metadataObjectTypes = wanted.filter { output.availableMetadataObjectTypes.contains($0) }
        let preview = AVCaptureVideoPreviewLayer(session: session)
        preview.videoGravity = .resizeAspectFill
        preview.frame = view.bounds
        view.layer.addSublayer(preview)

        let close = UIButton(type: .system)
        close.setTitle("✕", for: .normal)
        close.titleLabel?.font = .systemFont(ofSize: 28, weight: .semibold)
        close.tintColor = .white
        close.accessibilityLabel = "Kapat"
        close.frame = CGRect(x: 16, y: 56, width: 56, height: 56)
        close.addTarget(self, action: #selector(cancelTapped), for: .touchUpInside)
        view.addSubview(close)
        DispatchQueue.global(qos: .userInitiated).async { self.session.startRunning() }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        view.layer.sublayers?.compactMap { $0 as? AVCaptureVideoPreviewLayer }.forEach { $0.frame = view.bounds }
    }

    @objc private func cancelTapped() { finish(nil, nil) }

    func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput metadataObjects: [AVMetadataObject], from connection: AVCaptureConnection) {
        guard let code = metadataObjects.first as? AVMetadataMachineReadableCodeObject, let raw = code.stringValue else { return }
        let format: String
        switch code.type {
        case .ean13: format = "EAN_13"
        case .ean8: format = "EAN_8"
        case .upce: format = "UPC_E"
        case .qr: format = "QR_CODE"
        case .dataMatrix: format = "GS1_DATA_MATRIX"
        case .code128: format = "CODE_128"
        default: format = "BARCODE"
        }
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        finish(raw, format)
    }

    private func finish(_ raw: String?, _ format: String?) {
        guard !finished else { return }
        finished = true
        if session.isRunning { session.stopRunning() }
        let callback = done
        if presentingViewController != nil {
            dismiss(animated: true) { callback(raw, format) }
        } else {
            callback(raw, format)
        }
    }
}
