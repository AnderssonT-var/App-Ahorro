//
//  GoalWizardView.swift
//  Ahorro
//
//  Asistente para crear una meta en 4 pasos, igual que en Android:
//  plantilla, tabla, personalización y vista previa.
//

import SwiftUI

enum GoalTemplate: CaseIterable, Identifiable {
    case weeks52, envelopes100, days365, free

    var id: Self { self }

    var title: String {
        switch self {
        case .weeks52: "Reto de 52 semanas"
        case .envelopes100: "Reto de 100 sobres"
        case .days365: "Reto de 365 días"
        case .free: "Meta libre"
        }
    }

    var detail: String {
        switch self {
        case .weeks52: "Cada semana ahorras un poco más: 1, 2, 3… hasta 52."
        case .envelopes100: "100 sobres numerados. Elige uno al azar y guarda su monto."
        case .days365: "Un poquito cada día, de 1 a 5: suma 1.095 en un año."
        case .free: "Tú eliges el monto, las casillas y el estilo."
        }
    }

    var symbol: String {
        switch self {
        case .weeks52: "calendar"
        case .envelopes100: "envelope.fill"
        case .days365: "sun.max.fill"
        case .free: "slider.horizontal.3"
        }
    }

    var defaultName: String {
        switch self {
        case .weeks52: "52 semanas"
        case .envelopes100: "100 sobres"
        case .days365: "365 días"
        case .free: ""
        }
    }

    /// Casillas fijas del reto (nil en la meta libre).
    var fixedAmounts: [Double]? {
        switch self {
        case .weeks52: (1...52).map(Double.init)
        case .envelopes100: (1...100).map(Double.init)
        case .days365: (0..<365).map { Double($0 / 73 + 1) }
        case .free: nil
        }
    }
}

struct GoalWizardView: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss

    @State private var step = 0
    @State private var template: GoalTemplate = .weeks52
    @State private var name = ""
    @State private var targetText = "1000"
    @State private var style: TableStyle = .sequential
    @State private var count = 24
    @State private var hasDeadline = false
    @State private var deadline = Calendar.current.date(byAdding: .month, value: 6, to: Date()) ?? Date()
    @State private var category: GoalCategory = .other
    @State private var themeName = GoalTheme.sage.rawValue
    @State private var iconName = "target"
    @State private var motivation = ""
    @State private var initialText = ""

    private let stepCount = 4
    private let counts = [12, 16, 24, 36, 52, 100]

    private var target: Double { Double(targetText.replacingOccurrences(of: ",", with: ".")) ?? 0 }
    private var initialSaved: Double { Double(initialText.replacingOccurrences(of: ",", with: ".")) ?? 0 }

    private var previewAmounts: [Double] {
        if let fixed = template.fixedAmounts { return fixed }
        guard target > 0 else { return [] }
        return style == .sequential ? TableGenerator.sequential(target: target) : TableGenerator.pattern(target: target, count: count)
    }

    private var canContinue: Bool {
        switch step {
        case 1: template.fixedAmounts != nil || target > 0
        default: true
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack(spacing: 6) {
                    ForEach(0..<stepCount, id: \.self) { index in
                        Capsule()
                            .fill(index <= step ? Color.accentC : Color.borderC)
                            .frame(height: 5)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 6)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Paso \(step + 1) de \(stepCount)")

                ScrollView {
                    VStack(alignment: .leading, spacing: 18) {
                        switch step {
                        case 0: templateStep
                        case 1: tableStep
                        case 2: appearanceStep
                        default: previewStep
                        }
                    }
                    .padding(20)
                    .padding(.bottom, 20)
                }

                HStack(spacing: 10) {
                    if step > 0 {
                        Button { withAnimation(.snappy) { step -= 1 } } label: {
                            Text("Atrás")
                                .font(.system(size: 17, weight: .semibold, design: .rounded))
                                .foregroundColor(.textC)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 16)
                                .overlay(Capsule().stroke(Color.borderC, lineWidth: 1.5))
                        }
                        .buttonStyle(.plain)
                    }
                    Button {
                        if step < stepCount - 1 {
                            withAnimation(.snappy) { step += 1 }
                        } else {
                            save()
                        }
                    } label: {
                        Text(step < stepCount - 1 ? "Siguiente" : "Guardar meta")
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .foregroundColor(.onAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 16)
                            .background(Color.accentC.opacity(canContinue ? 1 : 0.4))
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .disabled(!canContinue)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 14)
            }
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Nueva meta")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
            }
        }
    }

    // MARK: Paso 1: plantilla

    private var templateStep: some View {
        VStack(alignment: .leading, spacing: 12) {
            stepTitle("¿Cómo quieres ahorrar?")
            ForEach(GoalTemplate.allCases) { option in
                Button {
                    template = option
                    if name.isEmpty || GoalTemplate.allCases.map(\.defaultName).contains(name) {
                        name = option.defaultName
                    }
                } label: {
                    HStack(spacing: 14) {
                        Image(systemName: option.symbol)
                            .font(.system(size: 19, weight: .semibold))
                            .foregroundColor(template == option ? .white : .accentStrong)
                            .frame(width: 48, height: 48)
                            .background(template == option ? Color.accentC : Color.chipC)
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                        VStack(alignment: .leading, spacing: 3) {
                            Text(option.title)
                                .font(.system(size: 17, weight: .semibold, design: .rounded))
                                .foregroundColor(.textC)
                            Text(option.detail)
                                .font(.system(size: 13, design: .rounded))
                                .foregroundColor(.mutedC)
                                .multilineTextAlignment(.leading)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(14)
                    .background(Color.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 20))
                    .overlay(
                        RoundedRectangle(cornerRadius: 20)
                            .stroke(template == option ? Color.accentC : Color.borderC,
                                    lineWidth: template == option ? 2 : 1)
                    )
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(template == option ? .isSelected : [])
            }
        }
        .onAppear { if name.isEmpty { name = template.defaultName } }
    }

    // MARK: Paso 2: tabla

    private var tableStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            stepTitle("Tu tabla de ahorro")
            field("Nombre de la meta") {
                TextField("Ej. Para mi moto", text: $name)
            }
            if template == .free {
                field("Monto de la meta (\(settings.currency.currencyCode))") {
                    TextField("1000", text: $targetText).keyboardType(.decimalPad)
                }
                VStack(alignment: .leading, spacing: 8) {
                    label("Estilo de tabla")
                    Picker("Estilo", selection: $style) {
                        ForEach(TableStyle.allCases, id: \.self) { Text($0.rawValue).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    Text(style == .sequential ? "Casillas automáticas ($1, $2, $3…)." : "Montos variados repartidos en las casillas que elijas.")
                        .font(.system(size: 13, design: .rounded)).foregroundColor(.mutedC)
                }
                if style == .pattern {
                    VStack(alignment: .leading, spacing: 8) {
                        label("Cantidad de casillas")
                        Picker("Casillas", selection: $count) {
                            ForEach(counts, id: \.self) { Text("\($0)").tag($0) }
                        }
                        .pickerStyle(.segmented)
                    }
                }
            } else {
                Text("\(previewAmounts.count) casillas que suman \(fmt(previewAmounts.reduce(0, +), currency: settings.currency)).")
                    .font(.system(size: 15, design: .rounded))
                    .foregroundColor(.mutedC)
            }
            VStack(alignment: .leading, spacing: 8) {
                label("Categoría")
                CategoryPicker(selection: $category)
            }
            VStack(alignment: .leading, spacing: 8) {
                Toggle("Fecha límite (opcional)", isOn: $hasDeadline)
                    .font(.system(size: 15, weight: .semibold, design: .rounded))
                    .foregroundColor(.textC)
                    .tint(.accentC)
                if hasDeadline {
                    DatePicker("Fecha límite", selection: $deadline, in: Date()..., displayedComponents: .date)
                }
            }
            .padding(14)
            .background(Color.surface)
            .clipShape(RoundedRectangle(cornerRadius: 18))
        }
    }

    // MARK: Paso 3: personalización

    private var appearanceStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            stepTitle("Personaliza tu meta")
            VStack(alignment: .leading, spacing: 8) {
                label("Tema")
                GoalThemePicker(themeName: $themeName)
            }
            VStack(alignment: .leading, spacing: 8) {
                label("Ícono")
                GoalIconPicker(iconName: $iconName)
            }
            field("Frase de motivación (opcional)") {
                TextField("Ej.: Para mi viaje a la playa", text: $motivation, axis: .vertical)
                    .lineLimit(1...3)
            }
            Text("La foto de portada la puedes poner después desde la meta, en «Personalizar meta».")
                .font(.system(size: 13, design: .rounded))
                .foregroundColor(.mutedC)
        }
    }

    // MARK: Paso 4: vista previa

    private var previewStep: some View {
        let amounts = previewAmounts
        return VStack(alignment: .leading, spacing: 16) {
            stepTitle("Vista previa")
            HStack(spacing: 14) {
                ZStack {
                    RoundedRectangle(cornerRadius: 18).fill(GoalTheme(themeName: themeName).gradient)
                    Image(systemName: iconName)
                        .font(.system(size: 28, weight: .semibold))
                        .foregroundColor(.white)
                }
                .frame(width: 72, height: 72)
                VStack(alignment: .leading, spacing: 4) {
                    Text(name.isEmpty ? "Meta de ahorro" : name)
                        .font(.system(size: 19, weight: .bold, design: .rounded))
                        .foregroundColor(.textC)
                    Text("\(amounts.count) casillas · \(fmt(amounts.reduce(0, +), currency: settings.currency))")
                        .font(.system(size: 14, design: .rounded))
                        .foregroundColor(.mutedC)
                    Text(category.title)
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundColor(.accentStrong)
                }
            }
            VStack(alignment: .leading, spacing: 10) {
                label("Primeras casillas")
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 8) {
                    ForEach(Array(amounts.prefix(12).enumerated()), id: \.offset) { _, amount in
                        Text(fmt(amount, currency: settings.currency))
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                            .foregroundColor(.textC)
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(Color.surface2)
                            .clipShape(Capsule())
                    }
                }
                if amounts.count > 12 {
                    Text("y \(amounts.count - 12) casillas más")
                        .font(.system(size: 13, design: .rounded))
                        .foregroundColor(.mutedC)
                }
            }
            .padding(16)
            .background(Color.surface)
            .clipShape(RoundedRectangle(cornerRadius: 20))
            field("¿Ya tienes algo ahorrado? (opcional)") {
                TextField("0", text: $initialText).keyboardType(.decimalPad)
            }
            Text("Se suma desde el inicio y cuenta para tu avance.")
                .font(.system(size: 13, design: .rounded))
                .foregroundColor(.mutedC)
        }
    }

    // MARK: Piezas

    private func stepTitle(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 26, weight: .bold, design: .rounded))
            .foregroundColor(.textC)
    }

    private func label(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 15, weight: .semibold, design: .rounded))
            .foregroundColor(.textC)
    }

    private func field<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            label(title)
            content()
                .font(.system(size: 17, design: .rounded))
                .padding(14)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.borderC))
        }
    }

    private func save() {
        let amounts = previewAmounts
        guard !amounts.isEmpty else { return }
        store.addGoal(
            name: name,
            target: amounts.reduce(0, +),
            style: style,
            count: count,
            deadline: hasDeadline ? deadline : nil,
            iconName: iconName,
            themeName: themeName,
            motivation: motivation,
            category: category,
            customAmounts: template.fixedAmounts,
            initialSaved: max(0, initialSaved)
        )
        dismiss()
    }
}
