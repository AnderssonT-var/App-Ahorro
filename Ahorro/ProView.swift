//
//  ProView.swift
//  Ahorro
//
//  «Ahorro Pro»: pago único con StoreKit 2, mismo producto que en Android
//  (`ahorro_pro`). Mientras la app no esté en la App Store la compra aparece
//  como no disponible y todo sigue desbloqueado (ver DECISIONES.md).
//

import Combine
import StoreKit
import SwiftUI

@MainActor
final class ProStore: ObservableObject {
    static let productID = "ahorro_pro"

    @Published private(set) var product: Product?
    @Published private(set) var isPurchased = false
    @Published private(set) var isLoading = false
    @Published var message: String?

    private var updates: Task<Void, Never>?

    init() {
        updates = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let transaction) = result {
                    await transaction.finish()
                    await self?.refreshEntitlement()
                }
            }
        }
        Task { await load() }
    }

    func load() async {
        isLoading = true
        defer { isLoading = false }
        product = try? await Product.products(for: [Self.productID]).first
        await refreshEntitlement()
    }

    func refreshEntitlement() async {
        var owned = false
        for await result in Transaction.currentEntitlements {
            if case .verified(let transaction) = result, transaction.productID == Self.productID,
               transaction.revocationDate == nil {
                owned = true
            }
        }
        isPurchased = owned
    }

    func buy() async {
        guard let product else {
            message = "La compra no está disponible ahora en la App Store."
            return
        }
        do {
            switch try await product.purchase() {
            case .success(let verification):
                if case .verified(let transaction) = verification {
                    await transaction.finish()
                    isPurchased = true
                    message = "¡Gracias! Ahorro Pro ya está activo."
                } else {
                    message = "No pudimos verificar la compra. Inténtalo de nuevo."
                }
            case .pending:
                message = "Tu pago está pendiente. Ahorro Pro se activará cuando se confirme."
            case .userCancelled:
                message = "Compra cancelada."
            @unknown default:
                break
            }
        } catch {
            message = "Algo salió mal con la App Store. Inténtalo de nuevo."
        }
    }

    func restore() async {
        do {
            try await AppStore.sync()
            await refreshEntitlement()
            message = isPurchased
                ? "Compra restaurada. ¡Ahorro Pro está activo!"
                : "No encontramos una compra de Ahorro Pro en esta cuenta de Apple."
        } catch {
            message = "Sin conexión. Inténtalo cuando tengas internet."
        }
    }
}

struct ProView: View {
    @EnvironmentObject private var pro: ProStore

    private let features: [(String, String)] = [
        ("infinity", "Metas ilimitadas"),
        ("paintpalette.fill", "Todos los temas de color"),
        ("photo.fill", "Foto de portada en cada meta"),
        ("rectangle.3.group.fill", "Widget en la pantalla de inicio"),
        ("doc.richtext.fill", "Reportes en PDF para compartir"),
        ("faceid", "Bloqueo con Face ID"),
        ("repeat", "Depósitos programados"),
        ("externaldrive.fill", "Guardar y recuperar copias de tus metas"),
        ("person.2.fill", "Crear metas compartidas"),
        ("bell.badge.fill", "Varios recordatorios por meta"),
        ("nosign", "Sin anuncios"),
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                VStack(alignment: .leading, spacing: 8) {
                    Image(systemName: "star.fill")
                        .font(.system(size: 26, weight: .bold))
                        .foregroundColor(Color(hex: "F6CF5B"))
                    Text("Ahorro Pro")
                        .font(.system(size: 34, weight: .bold, design: .rounded))
                        .foregroundColor(.textC)
                    Text("Todo lo que necesitas para cumplir todas tus metas.")
                        .font(.system(size: 16, design: .rounded))
                        .foregroundColor(.mutedC)
                }
                .padding(22)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.inkC)
                .clipShape(RoundedRectangle(cornerRadius: 28))
                .inkSurface()

                VStack(alignment: .leading, spacing: 14) {
                    ForEach(features, id: \.1) { symbol, title in
                        HStack(spacing: 14) {
                            Image(systemName: symbol)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(.accentC)
                                .frame(width: 34, height: 34)
                                .background(Color.chipC)
                                .clipShape(Circle())
                            Text(title)
                                .font(.system(size: 16, design: .rounded))
                                .foregroundColor(.textC)
                        }
                    }
                }
                .padding(18)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 22))

                if pro.isPurchased {
                    Label("¡Ya tienes Ahorro Pro!", systemImage: "checkmark.seal.fill")
                        .font(.system(size: 17, weight: .bold, design: .rounded))
                        .foregroundColor(.accentStrong)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                } else {
                    Button { Task { await pro.buy() } } label: {
                        Text(buyTitle)
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .foregroundColor(.onAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 17)
                            .background(Color.accentC)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    Text("Pago único, para siempre.")
                        .font(.system(size: 13, design: .rounded))
                        .foregroundColor(.mutedC)
                        .frame(maxWidth: .infinity)
                    Button("Restaurar compra") { Task { await pro.restore() } }
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .foregroundColor(.accentStrong)
                        .frame(maxWidth: .infinity)
                    if pro.product == nil && !pro.isLoading {
                        Text("La compra estará disponible cuando Ahorro llegue a la App Store. Mientras tanto, todo está desbloqueado en tu iPhone.")
                            .font(.system(size: 13, design: .rounded))
                            .foregroundColor(.mutedC)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                    }
                }
            }
            .padding(18)
        }
        .background(Color.bg.ignoresSafeArea())
        .navigationTitle("Pro")
        .navigationBarTitleDisplayMode(.inline)
        .alert(pro.message ?? "", isPresented: Binding(
            get: { pro.message != nil },
            set: { if !$0 { pro.message = nil } }
        )) {
            Button("Aceptar", role: .cancel) { pro.message = nil }
        }
    }

    private var buyTitle: String {
        if let product = pro.product { return "Comprar por \(product.displayPrice)" }
        return pro.isLoading ? "Cargando precio…" : "Comprar Ahorro Pro"
    }
}
