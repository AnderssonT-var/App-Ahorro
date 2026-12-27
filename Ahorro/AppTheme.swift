//
//  AppTheme.swift
//  Ahorro
//
//  Temas de color de la app, iguales a los de Ahorro para Android:
//  «Clásico» (crema, azul marino y rojo ladrillo) por defecto y siete más,
//  elegidos en Ajustes › Tema como en Google Messages.
//
//  Reparto 60-30-10: el fondo crema (60 %), el color fuerte o «tinta»
//  (30 %: contador del inicio y hoja del detalle) y el color principal
//  (10 %: botones y casillas marcadas).
//
//  El modo oscuro usa la misma tinta: por eso la hoja del detalle se pinta
//  forzando `.dark` y sus tarjetas quedan como en Android.
//

import SwiftUI
import UIKit

enum AppTheme: Int, CaseIterable, Identifiable {
    case classic
    case sky
    case blue
    case lavender
    case sage
    case peach
    case rose
    case graphite

    var id: Int { rawValue }

    var title: String {
        switch self {
        case .classic: "Clásico"
        case .sky: "Cielo"
        case .blue: "Azul"
        case .lavender: "Lavanda"
        case .sage: "Salvia"
        case .peach: "Durazno"
        case .rose: "Rosa"
        case .graphite: "Grafito"
        }
    }

    /// bg, surface, surface2, chip, ink, main, deep, onDark (mismos valores que Android).
    private var hexList: [UInt32] {
        switch self {
        case .classic: return [0xECDBBA, 0xF7EFDF, 0xE3CFA6, 0xF1E5CC, 0x2D4263, 0xC84B31, 0xA23A22, 0xF0A08C]
        case .sky: return [0xE3F2FD, 0xF8FCFF, 0xD3E8F6, 0xDCEEFB, 0x0A3546, 0x2389AB, 0x0F5F7A, 0x8FD0E6]
        case .blue: return [0xEDF0FF, 0xFBFBFF, 0xDCE1F7, 0xE3E7FB, 0x232F4E, 0x52689A, 0x3E5385, 0xAEBEE8]
        case .lavender: return [0xF6EBFE, 0xFDF9FF, 0xE9D9F6, 0xF0E3FB, 0x342347, 0x7A57A8, 0x63438F, 0xCDB2EC]
        case .sage: return [0xEAF3E0, 0xFAFCF7, 0xD8E5CB, 0xE1EDD5, 0x2B3427, 0x6F7D64, 0x4F5A47, 0xC3D1B6]
        case .peach: return [0xFFEDE6, 0xFFFAF7, 0xF7D9CC, 0xFCE3D8, 0x461F0E, 0xC2440C, 0xA23A08, 0xF6AE8E]
        case .rose: return [0xFDECEF, 0xFFF9FA, 0xF3D6DC, 0xF9E1E6, 0x46202C, 0xB0475F, 0x92384E, 0xEEA9B8]
        case .graphite: return [0xEFEFEF, 0xFFFFFF, 0xDDDDDD, 0xE6E6E6, 0x202226, 0x5A606A, 0x3A3F46, 0xC4C8CE]
        }
    }

    private struct Hexes {
        let bg: UInt32, surface: UInt32, surface2: UInt32, chip: UInt32
        let ink: UInt32, main: UInt32, deep: UInt32, onDark: UInt32
    }

    private var hexes: Hexes {
        let v = hexList
        return Hexes(bg: v[0], surface: v[1], surface2: v[2], chip: v[3],
                     ink: v[4], main: v[5], deep: v[6], onDark: v[7])
    }

    var bgUI: UIColor { UIColor(rgb: hexes.bg) }
    var surfaceUI: UIColor { UIColor(rgb: hexes.surface) }
    var inkUI: UIColor { UIColor(rgb: hexes.ink) }
    var mainUI: UIColor { UIColor(rgb: hexes.main) }

    var ink: Color { Color(uiColor: inkUI) }
    var main: Color { Color(uiColor: mainUI) }
    var background: Color { Color(uiColor: bgUI) }
    var chip: Color { Color(uiColor: UIColor(rgb: hexes.chip)) }

    /// Colores ya resueltos para un modo. `dark` también se usa dentro de la
    /// hoja de color tinta en modo claro.
    func palette(dark: Bool) -> AhorroPalette {
        let h = hexes
        let ink = UIColor(rgb: h.ink)
        let main = UIColor(rgb: h.main)
        let white = UIColor.white
        if dark {
            return AhorroPalette(
                bg: ink.mixed(with: .black, 0.45),
                surface: ink.mixed(with: white, 0.07),
                surface2: ink.mixed(with: white, 0.14),
                border: UIColor(rgb: 0xF5F3EF).withAlphaComponent(0.10),
                text: UIColor(rgb: 0xF5F3EF),
                muted: ink.mixed(with: white, 0.72),
                muted2: ink.mixed(with: white, 0.52),
                accent: main,
                accentStrong: UIColor(rgb: h.onDark),
                danger: UIColor(rgb: 0xF0A99F),
                chip: ink.mixed(with: white, 0.11)
            )
        }
        let bg = UIColor(rgb: h.bg)
        let text = UIColor(rgb: 0x191919)
        return AhorroPalette(
            bg: bg,
            surface: UIColor(rgb: h.surface),
            surface2: UIColor(rgb: h.surface2),
            border: ink.withAlphaComponent(0.10),
            text: text,
            muted: text.mixed(with: bg, 0.42),
            muted2: text.mixed(with: bg, 0.58),
            accent: main,
            accentStrong: UIColor(rgb: h.deep),
            danger: UIColor(rgb: 0xA6473F),
            chip: UIColor(rgb: h.chip)
        )
    }

    // MARK: Tema actual

    static let storageKey = "settings.theme"

    /// Se lee en cada resolución de color, así un cambio de tema se ve en
    /// cuanto la vista se vuelve a dibujar.
    static var current: AppTheme {
        AppTheme(rawValue: UserDefaults.standard.integer(forKey: storageKey)) ?? .classic
    }
}

struct AhorroPalette {
    let bg: UIColor
    let surface: UIColor
    let surface2: UIColor
    let border: UIColor
    let text: UIColor
    let muted: UIColor
    let muted2: UIColor
    let accent: UIColor
    let accentStrong: UIColor
    let danger: UIColor
    let chip: UIColor
}

extension Color {
    private static func themed(_ pick: @escaping (AhorroPalette) -> UIColor) -> Color {
        Color(uiColor: UIColor { traits in
            pick(AppTheme.current.palette(dark: traits.userInterfaceStyle == .dark))
        })
    }

    static var bg: Color { themed(\.bg) }
    static var surface: Color { themed(\.surface) }
    static var surface2: Color { themed(\.surface2) }
    static var borderC: Color { themed(\.border) }
    static var textC: Color { themed(\.text) }
    static var mutedC: Color { themed(\.muted) }
    static var mutedC2: Color { themed(\.muted2) }
    /// Color principal (10 %): botones y casillas marcadas. Lleva texto blanco.
    static var accentC: Color { themed(\.accent) }
    /// Acento para textos: legible sobre el fondo del modo actual.
    static var accentStrong: Color { themed(\.accentStrong) }
    static var dangerC: Color { themed(\.danger) }
    static var chipC: Color { themed(\.chip) }
    /// Texto sobre `accentC`.
    static var onAccent: Color { .white }
    /// Color fuerte del tema (30 %): contador del inicio y hoja del detalle.
    static var inkC: Color { AppTheme.current.ink }
}

extension UIColor {
    convenience init(rgb: UInt32) {
        self.init(
            red: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1
        )
    }

    /// Mezcla lineal con otro color (t = 0 deja este color, 1 deja `other`).
    func mixed(with other: UIColor, _ t: CGFloat) -> UIColor {
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
        getRed(&r1, green: &g1, blue: &b1, alpha: &a1)
        other.getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
        return UIColor(
            red: r1 + (r2 - r1) * t,
            green: g1 + (g2 - g1) * t,
            blue: b1 + (b2 - b1) * t,
            alpha: a1 + (a2 - a1) * t
        )
    }
}

// MARK: - Hoja de color tinta

private struct OuterColorSchemeKey: EnvironmentKey {
    static let defaultValue: ColorScheme? = nil
}

extension EnvironmentValues {
    /// El modo de color de fuera de la hoja tinta, para que las hojas
    /// modales que se abren desde dentro no salgan pintadas de tinta.
    var outerColorScheme: ColorScheme? {
        get { self[OuterColorSchemeKey.self] }
        set { self[OuterColorSchemeKey.self] = newValue }
    }
}

private struct InkSurfaceModifier: ViewModifier {
    @Environment(\.colorScheme) private var scheme

    func body(content: Content) -> some View {
        content
            .environment(\.outerColorScheme, scheme)
            .environment(\.colorScheme, .dark)
    }
}

private struct RestoreOuterSchemeModifier: ViewModifier {
    @Environment(\.outerColorScheme) private var outer

    func body(content: Content) -> some View {
        if let outer {
            content.environment(\.colorScheme, outer)
        } else {
            content
        }
    }
}

extension View {
    /// Pinta el contenido con la paleta de la tinta (como `inkAhorro` en Android).
    func inkSurface() -> some View { modifier(InkSurfaceModifier()) }

    /// Para hojas modales abiertas desde dentro de una zona tinta.
    func restoringOuterColorScheme() -> some View { modifier(RestoreOuterSchemeModifier()) }
}

// MARK: - Miniatura de tema (como Google Messages)

struct ThemeTile: View {
    let theme: AppTheme
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                ZStack {
                    RoundedRectangle(cornerRadius: 16)
                        .fill(theme.background)
                    VStack(alignment: .leading, spacing: 7) {
                        Capsule().fill(Color.white.opacity(0.85)).frame(width: 26, height: 8)
                        HStack {
                            Spacer()
                            Capsule().fill(theme.main).frame(width: 30, height: 10)
                        }
                        Spacer()
                        Capsule().fill(theme.ink).frame(height: 10)
                    }
                    .padding(9)
                    if selected {
                        Image(systemName: "checkmark")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundColor(theme.ink)
                            .frame(width: 26, height: 26)
                            .background(Color.white)
                            .clipShape(Circle())
                    }
                }
                .frame(width: 64, height: 88)
                .overlay(
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(selected ? Color.textC : Color.borderC, lineWidth: selected ? 2.5 : 1)
                )
                Text(theme.title)
                    .font(.system(size: 12, weight: .medium, design: .rounded))
                    .foregroundColor(.textC)
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Tema \(theme.title)")
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
