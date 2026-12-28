//
//  GoalCategory.swift
//  Ahorro
//
//  Categorías de meta para los filtros de Inicio (igual que en Android).
//

import SwiftUI

enum GoalCategory: String, CaseIterable, Identifiable {
    case travel
    case home
    case emergency
    case tech
    case study
    case car
    case other

    var id: String { rawValue }

    var title: String {
        switch self {
        case .travel: "Viaje"
        case .home: "Casa"
        case .emergency: "Emergencia"
        case .tech: "Tecnología"
        case .study: "Estudios"
        case .car: "Auto"
        case .other: "Otra"
        }
    }

    var symbol: String {
        switch self {
        case .travel: "airplane"
        case .home: "house.fill"
        case .emergency: "cross.case.fill"
        case .tech: "iphone"
        case .study: "graduationcap.fill"
        case .car: "car.fill"
        case .other: "square.grid.2x2.fill"
        }
    }
}

/// Fila de filtros por categoría («Todas», «Viaje», …).
struct CategoryFilterRow: View {
    let categories: [GoalCategory]
    @Binding var selection: GoalCategory?

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                chip(title: "Todas", selected: selection == nil) { selection = nil }
                ForEach(categories) { category in
                    chip(title: category.title, selected: selection == category) { selection = category }
                }
            }
            .padding(.horizontal, 2)
        }
    }

    private func chip(title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundColor(selected ? .white : .textC)
                .padding(.horizontal, 16)
                .padding(.vertical, 9)
                .background(selected ? Color.inkC : Color.surface)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(selected ? Color.clear : Color.borderC))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Selector de categoría para crear o editar una meta.
struct CategoryPicker: View {
    @Binding var selection: GoalCategory

    var body: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 8) {
            ForEach(GoalCategory.allCases) { category in
                Button { selection = category } label: {
                    VStack(spacing: 6) {
                        Image(systemName: category.symbol)
                            .font(.system(size: 17, weight: .semibold))
                        Text(category.title)
                            .font(.system(size: 11, weight: .medium, design: .rounded))
                            .lineLimit(1)
                            .minimumScaleFactor(0.8)
                    }
                    .foregroundColor(selection == category ? .white : .textC)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(selection == category ? Color.accentC : Color.surface2)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selection == category ? .isSelected : [])
            }
        }
    }
}

/// Hoja para cambiar la categoría de una meta.
struct GoalCategorySheet: View {
    @EnvironmentObject private var store: Store
    @Environment(\.dismiss) private var dismiss
    let goal: Goal
    @State private var category: GoalCategory = .other

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                Text("Sirve para filtrar tus metas en Inicio.")
                    .font(.subheadline)
                    .foregroundColor(.mutedC)
                CategoryPicker(selection: $category)
                Spacer()
            }
            .padding(20)
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Categoría")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Guardar") {
                        store.setCategory(goal, category)
                        dismiss()
                    }
                }
            }
            .onAppear { category = goal.goalCategory }
        }
        .presentationDetents([.medium])
    }
}

/// Hoja para retirar dinero de una meta.
struct WithdrawSheet: View {
    @EnvironmentObject private var store: Store
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    let goal: Goal
    @State private var amountText = ""
    @State private var note = ""

    private var amount: Double {
        Double(amountText.replacingOccurrences(of: ",", with: ".")) ?? 0
    }

    private var tooMuch: Bool { amount > goal.saved + 0.000_001 }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Monto", text: $amountText)
                        .keyboardType(.decimalPad)
                    TextField("Motivo (opcional)", text: $note)
                } footer: {
                    if tooMuch {
                        Text("No puedes retirar más de lo ahorrado en esta meta (\(fmt(goal.saved, currency: settings.currency))).")
                            .foregroundColor(.dangerC)
                    } else {
                        Text("Úsalo si sacaste plata de esta meta. Tu avance baja, pero tus casillas marcadas se quedan.")
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Retirar dinero")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Retirar") {
                        store.withdraw(goal, amount: amount, note: note)
                        dismiss()
                    }
                    .disabled(amount <= 0 || tooMuch)
                }
            }
        }
        .presentationDetents([.medium])
    }
}
