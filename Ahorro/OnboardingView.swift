//
//  OnboardingView.swift
//  Ahorro
//
//  Animación de entrada, bienvenida de tres páginas y «Acerca de»,
//  iguales a los de Ahorro para Android.
//

import SwiftUI

// MARK: - Animación al abrir la app

/// ~1,8 s: crece un círculo, cae una moneda, sube «Ahorro» y aparece la
/// firma. Se salta tocando la pantalla y no corre con «Reducir movimiento».
struct IntroAnimationView: View {
    let onFinished: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var circle: CGFloat = 0
    @State private var ring: CGFloat = 0
    @State private var coin: CGFloat = 0
    @State private var word: CGFloat = 0
    @State private var sign: CGFloat = 0
    @State private var out: CGFloat = 0
    @State private var finished = false

    private var main: Color { AppTheme.current.main }
    private var ink: Color { AppTheme.current.ink }

    var body: some View {
        ZStack {
            ink.ignoresSafeArea()
            VStack(spacing: 0) {
                ZStack {
                    Circle()
                        .stroke(main.opacity(0.8 * (1 - ring)), lineWidth: 2)
                        .frame(width: 150 * (0.6 + 1.2 * ring), height: 150 * (0.6 + 1.2 * ring))
                    Circle()
                        .fill(RadialGradient(
                            colors: [main.mix(with: .white, by: 0.35), main, main.mix(with: .black, by: 0.2)],
                            center: UnitPoint(x: 0.35, y: 0.3),
                            startRadius: 0,
                            endRadius: 80
                        ))
                        .frame(width: 122 * circle, height: 122 * circle)
                    CoinMark(ink: ink, main: main)
                        .frame(width: 78, height: 78)
                        .rotationEffect(.degrees(Double(1 - coin) * -30))
                        .offset(y: (1 - coin) * -120)
                        .opacity(min(1, Double(coin) * 3))
                }
                .frame(width: 150, height: 150)

                Text("Ahorro")
                    .font(.system(size: 40, weight: .heavy, design: .rounded))
                    .tracking(6 - 7.6 * word)
                    .foregroundColor(Color(hex: "F1F5EF"))
                    .opacity(Double(word))
                    .offset(y: (1 - word) * 18)
                    .padding(.top, 18)

                Text("DESARROLLADO POR A.T.")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .tracking(2)
                    .foregroundColor(Color(hex: "BFCBBE"))
                    .opacity(Double(sign))
                    .padding(.top, 10)
            }
        }
        .opacity(Double(1 - out))
        .scaleEffect(1 + 0.04 * out)
        .contentShape(Rectangle())
        .onTapGesture { finish() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Ahorro. Desarrollado por A.T. Toca para continuar.")
        .accessibilityAddTraits(.isButton)
        .task { await run() }
    }

    private func run() async {
        if reduceMotion {
            finish()
            return
        }
        withAnimation(.timingCurve(0.2, 0.9, 0.3, 1.2, duration: 0.55)) { circle = 1 }
        withAnimation(.timingCurve(0.3, 0.7, 0.3, 1, duration: 0.9).delay(0.35)) { coin = 1 }
        withAnimation(.easeOut(duration: 1.4).delay(0.55)) { ring = 1 }
        withAnimation(.easeOut(duration: 0.6).delay(0.75)) { word = 1 }
        withAnimation(.easeOut(duration: 0.5).delay(1.1)) { sign = 1 }
        try? await Task.sleep(for: .milliseconds(1850))
        withAnimation(.easeIn(duration: 0.38)) { out = 1 }
        try? await Task.sleep(for: .milliseconds(380))
        finish()
    }

    private func finish() {
        guard !finished else { return }
        finished = true
        onFinished()
    }
}

/// Moneda con el signo de Ahorro.
private struct CoinMark: View {
    let ink: Color
    let main: Color

    var body: some View {
        GeometryReader { geometry in
            let side = min(geometry.size.width, geometry.size.height)
            ZStack {
                Circle().fill(ink).padding(side * 0.1)
                Image(systemName: "dollarsign")
                    .font(.system(size: side * 0.46, weight: .bold, design: .rounded))
                    .foregroundColor(main)
            }
            .frame(width: side, height: side)
        }
        .accessibilityHidden(true)
    }
}

// MARK: - Bienvenida

struct OnboardingView: View {
    @EnvironmentObject private var settings: AppSettings
    let onFinish: (_ createGoal: Bool) -> Void
    @State private var page = 0

    private let pages: [(symbol: String, title: String, body: String)] = [
        ("square.grid.3x3.fill", "Ahorra una casilla a la vez",
         "Ahorro convierte tu meta en una tabla de casillas. Cada vez que guardas dinero, marcas una y ves cómo avanzas."),
        ("trophy.fill", "Retos que sí se cumplen",
         "Usa el reto de 52 semanas, el de 100 sobres, el de 365 días o crea tu propia meta. Todo queda en tu iPhone y, si quieres, respaldado en tu iCloud."),
        ("dollarsign.circle.fill", "Elige tu moneda", "Puedes cambiarla después en Ajustes."),
    ]

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Spacer()
                if page < pages.count - 1 {
                    Button("Omitir") { onFinish(false) }
                        .font(.system(size: 16, weight: .semibold, design: .rounded))
                        .foregroundColor(.mutedC)
                }
            }
            .frame(height: 44)
            .padding(.horizontal, 22)

            TabView(selection: $page) {
                ForEach(pages.indices, id: \.self) { index in
                    pageView(index).tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))

            HStack(spacing: 8) {
                ForEach(pages.indices, id: \.self) { index in
                    Capsule()
                        .fill(index == page ? Color.accentC : Color.borderC)
                        .frame(width: index == page ? 22 : 8, height: 8)
                }
            }
            .animation(.snappy, value: page)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Página \(page + 1) de \(pages.count)")
            .padding(.bottom, 20)

            VStack(spacing: 10) {
                if page < pages.count - 1 {
                    primaryButton("Siguiente") { withAnimation { page += 1 } }
                } else {
                    primaryButton("Crear mi primera meta") { onFinish(true) }
                    Button("Ahora no") { onFinish(false) }
                        .font(.system(size: 16, weight: .semibold, design: .rounded))
                        .foregroundColor(.textC)
                        .padding(.vertical, 10)
                }
            }
            .padding(.horizontal, 22)
            .padding(.bottom, 24)
        }
        .background(Color.bg.ignoresSafeArea())
    }

    private func pageView(_ index: Int) -> some View {
        let item = pages[index]
        return VStack(alignment: .leading, spacing: 18) {
            Spacer()
            Image(systemName: item.symbol)
                .font(.system(size: 44, weight: .semibold))
                .foregroundColor(.white)
                .frame(width: 110, height: 110)
                .background(Color.inkC)
                .clipShape(RoundedRectangle(cornerRadius: 32))
            Text(item.title)
                .font(.system(size: 34, weight: .bold, design: .rounded))
                .foregroundColor(.textC)
            Text(item.body)
                .font(.system(size: 17, design: .rounded))
                .foregroundColor(.mutedC)
            if index == pages.count - 1 {
                VStack(spacing: 8) {
                    ForEach(AppCurrency.allCases) { currency in
                        Button { settings.currency = currency } label: {
                            HStack {
                                Text(currency.rawValue)
                                    .font(.system(size: 16, weight: .bold, design: .rounded))
                                Text(currency.title)
                                    .font(.system(size: 16, design: .rounded))
                                Spacer()
                                if settings.currency == currency {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundColor(.accentC)
                                }
                            }
                            .foregroundColor(.textC)
                            .padding(16)
                            .background(Color.surface)
                            .clipShape(RoundedRectangle(cornerRadius: 18))
                            .overlay(
                                RoundedRectangle(cornerRadius: 18)
                                    .stroke(settings.currency == currency ? Color.accentC : Color.borderC,
                                            lineWidth: settings.currency == currency ? 2 : 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.top, 6)
            }
            Spacer()
            Spacer()
        }
        .padding(.horizontal, 26)
    }

    private func primaryButton(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 17, weight: .bold, design: .rounded))
                .foregroundColor(.onAccent)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 17)
                .background(Color.accentC)
                .clipShape(Capsule())
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Acerca de

struct AboutView: View {
    private var version: String {
        let short = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"
        let build = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "1"
        return "\(short) (\(build))"
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                ZStack {
                    Circle().fill(Color.inkC)
                    CoinMark(ink: AppTheme.current.main, main: .white)
                        .frame(width: 70, height: 70)
                }
                .frame(width: 110, height: 110)
                .padding(.top, 30)
                Text("Ahorro")
                    .font(.system(size: 34, weight: .bold, design: .rounded))
                    .foregroundColor(.textC)
                Text("Versión \(version)")
                    .font(.system(size: 15, design: .rounded))
                    .foregroundColor(.mutedC)
                Text("Ahorro guarda tus metas solo en tu iPhone y, si lo activas, en tu iCloud. Sin cuentas, sin servidores propios y sin datos personales.")
                    .font(.system(size: 16, design: .rounded))
                    .foregroundColor(.textC)
                    .multilineTextAlignment(.center)
                    .padding(20)
                    .background(Color.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 22))
                    .padding(.top, 8)
                VStack(spacing: 4) {
                    Text("Desarrollado por A.T.")
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .foregroundColor(.textC)
                    Text("Tovel")
                        .font(.system(size: 13, design: .rounded))
                        .foregroundColor(.mutedC)
                    Link("tovelsoftware.com", destination: URL(string: "https://tovelsoftware.com")!)
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundColor(.accentStrong)
                        .padding(.top, 2)
                }
                .padding(.top, 10)
            }
            .padding(20)
        }
        .background(Color.bg.ignoresSafeArea())
        .navigationTitle("Acerca de")
        .navigationBarTitleDisplayMode(.inline)
    }
}

