//
//  SharedGoalsViews.swift
//  Ahorro
//
//  Pantallas de metas compartidas (igual que en Android): sección en Inicio,
//  detalle con integrantes e historial por participante, aportar, crear y
//  unirse con un código.
//

import SwiftUI

private func cents(_ value: Double) -> Int64 { Int64((value * 100).rounded()) }
private func parseAmount(_ text: String) -> Double { Double(text.replacingOccurrences(of: ",", with: ".")) ?? 0 }

// MARK: - Sección de Inicio

struct HomeSharedSection: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @State private var showingCreate = false
    @State private var showingJoin = false

    var body: some View {
        if shared.isAvailable {
            VStack(alignment: .leading, spacing: 12) {
                Text("Metas compartidas")
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .foregroundColor(.textC)
                    .padding(.horizontal, 4)
                    .padding(.top, 6)
                if shared.goals.isEmpty {
                    HStack(alignment: .top, spacing: 14) {
                        Image(systemName: "person.2.fill")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(.accentStrong)
                            .frame(width: 46, height: 46)
                            .background(Color.chipC)
                            .clipShape(Circle())
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Ahorren juntos")
                                .font(.system(size: 17, weight: .semibold, design: .rounded))
                                .foregroundColor(.textC)
                            Text("Crea una meta con tu familia o tus amigos: cada uno aporta desde su teléfono y todos ven el avance al momento.")
                                .font(.system(size: 13, design: .rounded))
                                .foregroundColor(.mutedC)
                        }
                    }
                    .padding(16)
                    .background(Color.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 22))
                } else {
                    ForEach(shared.goals) { goal in
                        NavigationLink(value: HomeRoute.sharedGoal(goal.id)) { SharedGoalCard(goal: goal) }
                            .buttonStyle(.plain)
                    }
                }
                HStack(spacing: 10) {
                    outlineButton("plus", "Crear meta compartida") { showingCreate = true }
                    outlineButton("person.badge.plus", "Unirme con un código") { showingJoin = true }
                }
            }
            .sheet(isPresented: $showingCreate) { CreateSharedGoalSheet() }
            .sheet(isPresented: $showingJoin) { JoinSharedGoalSheet() }
        }
    }

    private func outlineButton(_ symbol: String, _ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: symbol)
                Text(title).multilineTextAlignment(.center)
            }
            .font(.system(size: 14, weight: .semibold, design: .rounded))
            .foregroundColor(.textC)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .padding(.horizontal, 8)
            .overlay(Capsule().stroke(Color.borderC, lineWidth: 1.5))
        }
        .buttonStyle(.plain)
    }
}

struct SharedGoalCard: View {
    let goal: SharedGoal

    private var currency: AppCurrency { AppCurrency(rawValue: goal.currency) ?? .usd }

    var body: some View {
        HStack(spacing: 14) {
            ZStack {
                RoundedRectangle(cornerRadius: 17).fill(GoalTheme(themeName: goal.theme).gradient)
                Image(systemName: SharedIcon.symbol(for: goal.icon))
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundColor(.white)
            }
            .frame(width: 76, height: 76)
            VStack(alignment: .leading, spacing: 3) {
                Text(goal.name)
                    .font(.system(size: 17, weight: .semibold, design: .rounded))
                    .foregroundColor(.textC)
                    .lineLimit(1)
                Text("\(goal.members.count) integrante\(goal.members.count == 1 ? "" : "s")")
                    .font(.system(size: 13, design: .rounded))
                    .foregroundColor(.mutedC)
                Text("\(fmt(goal.saved, currency: currency)) de \(fmt(goal.target, currency: currency))")
                    .font(.system(size: 15, weight: .semibold, design: .rounded))
                    .foregroundColor(.textC)
                Text(goal.remainingCents > 0 ? "Faltan \(fmt(goal.remaining, currency: currency))" : "¡Meta cumplida!")
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundColor(.accentStrong)
            }
            Spacer(minLength: 4)
            ProgressRing(progress: goal.progress, size: 52)
        }
        .padding(12)
        .padding(.trailing, 6)
        .background(Color.surface)
        .clipShape(RoundedRectangle(cornerRadius: 22))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color.borderC))
    }
}

// MARK: - Detalle

struct SharedGoalDetailView: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    let goalID: String
    @State private var showingContribute = false
    @State private var showingEdit = false
    @State private var confirmLeave = false
    @State private var confirmDelete = false
    @State private var errorMessage: String?
    @State private var expanded: Set<String> = []

    private var goal: SharedGoal? { shared.goal(goalID) }

    var body: some View {
        Group {
            if let goal {
                content(goal)
            } else {
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .background(Color.bg.ignoresSafeArea())
        .alert("No se pudo completar", isPresented: Binding(
            get: { errorMessage != nil }, set: { if !$0 { errorMessage = nil } }
        )) {
            Button("Aceptar", role: .cancel) { errorMessage = nil }
        } message: { Text(errorMessage ?? "") }
        .task { await shared.refresh() }
        .refreshable { await shared.refresh() }
    }

    private func content(_ goal: SharedGoal) -> some View {
        let currency = AppCurrency(rawValue: goal.currency) ?? .usd
        let isModerator = goal.isModerator(shared.myUID)
        return ScrollView {
            VStack(spacing: 16) {
                VStack(spacing: 6) {
                    Text(goal.remainingCents == 0 ? "¡Lo lograron!" : "¡Van juntos!")
                        .font(.system(size: 26, weight: .bold, design: .rounded))
                        .foregroundColor(.textC)
                    Text(fmt(goal.saved, currency: currency))
                        .font(.system(size: 46, weight: .heavy, design: .rounded))
                        .foregroundColor(.textC)
                        .contentTransition(.numericText())
                    Text("de \(fmt(goal.target, currency: currency)) · faltan \(fmt(goal.remaining, currency: currency))")
                        .font(.system(size: 15, design: .rounded))
                        .foregroundColor(.mutedC)
                    ProgressBar(progress: goal.progress, tint: .accentC, track: .chipC)
                        .frame(height: 10)
                        .padding(.top, 8)
                    Text("\(Int((goal.progress * 100).rounded())) %")
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundColor(.accentStrong)
                }
                .padding(.top, 8)

                HStack(spacing: 8) {
                    ForEach([25, 50, 75, 100], id: \.self) { step in
                        let reached = goal.progress * 100 >= Double(step)
                        VStack(spacing: 4) {
                            Image(systemName: reached ? "checkmark.circle.fill" : "clock")
                                .foregroundColor(reached ? .accentC : .mutedC2)
                            Text("\(step) %")
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundColor(.textC)
                            Text(fmt(goal.target * Double(step) / 100, currency: currency))
                                .font(.system(size: 11, design: .rounded))
                                .foregroundColor(.mutedC)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                .padding(14)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 22))

                VStack(alignment: .leading, spacing: 10) {
                    Text("CÓDIGO DE INVITACIÓN")
                        .font(.caption.weight(.bold)).tracking(1.2).foregroundColor(.mutedC)
                    HStack {
                        Text(InviteCode.pretty(goal.code))
                            .font(.system(size: 28, weight: .bold, design: .monospaced))
                            .foregroundColor(.textC)
                        Spacer()
                        ShareLink(item: "Únete a mi meta «\(goal.name)» en Ahorro con el código \(InviteCode.pretty(goal.code)).") {
                            Image(systemName: "square.and.arrow.up")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundColor(.white)
                                .frame(width: 44, height: 44)
                                .background(Color.inkC)
                                .clipShape(Circle())
                        }
                    }
                    Text("Compártelo: quien lo escriba en «Unirme con un código» entra a la meta.")
                        .font(.system(size: 13, design: .rounded)).foregroundColor(.mutedC)
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 22))

                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Text("INTEGRANTES").font(.caption.weight(.bold)).tracking(1.2).foregroundColor(.mutedC)
                        Spacer()
                        Text("\(goal.members.count)").font(.system(size: 14, weight: .semibold)).foregroundColor(.textC)
                    }
                    ForEach(goal.totalsByMember().filter(\.stillMember)) { total in
                        HStack(spacing: 12) {
                            Avatar(name: total.name)
                            VStack(alignment: .leading, spacing: 2) {
                                HStack(spacing: 6) {
                                    Text(total.name + (total.uid == shared.myUID ? " (Tú)" : ""))
                                        .font(.system(size: 16, weight: .medium, design: .rounded))
                                        .foregroundColor(.textC)
                                    if total.isModerator {
                                        Text("Moderador")
                                            .font(.system(size: 11, weight: .bold, design: .rounded))
                                            .foregroundColor(.white)
                                            .padding(.horizontal, 7).padding(.vertical, 3)
                                            .background(Color.accentC)
                                            .clipShape(Capsule())
                                    }
                                }
                                Text("\(fmt(Double(total.totalCents) / 100, currency: currency)) en \(total.contributions.count) aporte\(total.contributions.count == 1 ? "" : "s")")
                                    .font(.system(size: 13, design: .rounded)).foregroundColor(.mutedC)
                            }
                            Spacer()
                            if isModerator && total.uid != shared.myUID {
                                Button {
                                    Task {
                                        do { try await shared.removeMember(goal, uid: total.uid) }
                                        catch { errorMessage = error.localizedDescription }
                                    }
                                } label: {
                                    Image(systemName: "person.fill.xmark").foregroundColor(.mutedC)
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Quitar a \(total.name)")
                            }
                        }
                    }
                }
                .padding(16)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 22))

                VStack(alignment: .leading, spacing: 10) {
                    Text("HISTORIAL POR PARTICIPANTE").font(.caption.weight(.bold)).tracking(1.2).foregroundColor(.mutedC)
                    if goal.contributions.isEmpty {
                        Text("Todavía no hay aportes. ¡Sé el primero!")
                            .font(.footnote).foregroundColor(.mutedC)
                    }
                    ForEach(goal.totalsByMember().filter { !$0.contributions.isEmpty }) { total in
                        DisclosureGroup(isExpanded: Binding(
                            get: { expanded.contains(total.uid) },
                            set: { if $0 { expanded.insert(total.uid) } else { expanded.remove(total.uid) } }
                        )) {
                            ForEach(total.contributions) { contribution in
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(contribution.note ?? "Aporte")
                                            .font(.system(size: 15, design: .rounded)).foregroundColor(.textC)
                                        Text(dateFormatter.string(from: contribution.at))
                                            .font(.system(size: 12, design: .rounded)).foregroundColor(.mutedC)
                                    }
                                    Spacer()
                                    Text("+\(fmt(Double(contribution.amountCents) / 100, currency: currency))")
                                        .font(.system(size: 15, weight: .semibold, design: .rounded)).foregroundColor(.textC)
                                }
                                .padding(.vertical, 4)
                                .contextMenu {
                                    if contribution.uid == shared.myUID || isModerator {
                                        Button(role: .destructive) {
                                            Task {
                                                do { try await shared.deleteContribution(goal, contribution) }
                                                catch { errorMessage = error.localizedDescription }
                                            }
                                        } label: { Label("Borrar aporte", systemImage: "trash") }
                                    }
                                }
                            }
                        } label: {
                            HStack(spacing: 12) {
                                Avatar(name: total.name)
                                Text(total.name + (total.uid == shared.myUID ? " (Tú)" : ""))
                                    .font(.system(size: 16, weight: .medium, design: .rounded)).foregroundColor(.textC)
                                Spacer()
                                Text(fmt(Double(total.totalCents) / 100, currency: currency))
                                    .font(.system(size: 15, weight: .semibold, design: .rounded)).foregroundColor(.textC)
                            }
                        }
                        .tint(.mutedC)
                    }
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 22))

                Button(role: .destructive) {
                    if isModerator { confirmDelete = true } else { confirmLeave = true }
                } label: {
                    Text(isModerator ? "Eliminar meta para todos" : "Salir de la meta")
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .foregroundColor(.dangerC)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                }
            }
            .padding(18)
            .padding(.bottom, 90)
        }
        .overlay(alignment: .bottom) {
            Button { showingContribute = true } label: {
                HStack(spacing: 12) {
                    Image(systemName: "plus")
                        .font(.system(size: 15, weight: .bold)).foregroundColor(.white)
                        .frame(width: 40, height: 40).background(Color.black.opacity(0.78)).clipShape(Circle())
                    Text(goal.remainingCents > 0 ? "Aportar · Faltan \(fmt(goal.remaining, currency: currency))" : "Aportar")
                        .font(.system(size: 17, weight: .bold, design: .rounded)).foregroundColor(.onAccent)
                        .lineLimit(1).minimumScaleFactor(0.8)
                    Spacer()
                    Image(systemName: "arrow.right")
                        .font(.system(size: 15, weight: .bold)).foregroundColor(.white)
                        .frame(width: 40, height: 40).background(Color.black.opacity(0.78)).clipShape(Circle())
                }
                .padding(7)
                .background(Color.accentC)
                .clipShape(Capsule())
                .shadow(color: .black.opacity(0.25), radius: 14, y: 6)
            }
            .buttonStyle(.plain)
            .padding(.horizontal, 18)
            .padding(.bottom, 10)
        }
        .navigationTitle(goal.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if isModerator {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button { showingEdit = true } label: { Image(systemName: "pencil") }
                        .accessibilityLabel("Editar meta")
                }
            }
        }
        .sheet(isPresented: $showingContribute) { ContributeSheet(goal: goal) }
        .sheet(isPresented: $showingEdit) { EditSharedGoalSheet(goal: goal) }
        .alert("¿Salir de la meta?", isPresented: $confirmLeave) {
            Button("Cancelar", role: .cancel) { }
            Button("Salir", role: .destructive) {
                Task {
                    do { try await shared.leave(goal); dismiss() }
                    catch { errorMessage = error.localizedDescription }
                }
            }
        } message: { Text("Tus aportes se conservan en la meta.") }
        .alert("¿Eliminar la meta para todos?", isPresented: $confirmDelete) {
            Button("Cancelar", role: .cancel) { }
            Button("Eliminar", role: .destructive) {
                Task {
                    do { try await shared.delete(goal); dismiss() }
                    catch { errorMessage = error.localizedDescription }
                }
            }
        } message: { Text("Se borran la meta, sus integrantes y todos los aportes. No se puede deshacer.") }
    }
}

private struct Avatar: View {
    let name: String
    var body: some View {
        Text(String(name.prefix(1)).uppercased())
            .font(.system(size: 15, weight: .bold, design: .rounded))
            .foregroundColor(.white)
            .frame(width: 36, height: 36)
            .background(Circle().fill(Color.inkC))
    }
}

// MARK: - Hojas

private struct NameField: View {
    @Binding var name: String
    var body: some View {
        Section {
            TextField("Tu nombre", text: $name)
                .textContentType(.givenName)
        } header: {
            Text("Tu nombre en metas compartidas")
        } footer: {
            Text("Así te verán los demás integrantes. Puedes cambiarlo en Ajustes.")
        }
    }
}

struct CreateSharedGoalSheet: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var targetText = ""
    @State private var themeName = GoalTheme.sage.rawValue
    @State private var iconName = "house.fill"
    @State private var myName = ""
    @State private var saving = false
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            Form {
                Section("Meta") {
                    TextField("Ej. Casa nueva", text: $name)
                    TextField("Monto (\(settings.currency.currencyCode))", text: $targetText).keyboardType(.decimalPad)
                }
                Section("Personaliza") {
                    GoalThemePicker(themeName: $themeName).padding(.vertical, 4)
                    GoalIconPicker(iconName: $iconName).padding(.vertical, 4)
                }
                NameField(name: $myName)
                if let errorMessage {
                    Text(errorMessage).foregroundColor(.dangerC).font(.footnote)
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Meta compartida")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Crear") { Task { await create() } }
                        .disabled(saving || name.trimmingCharacters(in: .whitespaces).isEmpty
                                  || parseAmount(targetText) <= 0 || myName.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear { myName = settings.sharedName }
        }
    }

    private func create() async {
        saving = true
        defer { saving = false }
        let cleanName = myName.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            _ = try await shared.create(
                name: String(name.trimmingCharacters(in: .whitespacesAndNewlines).prefix(60)),
                targetCents: cents(parseAmount(targetText)), theme: themeName, iconSymbol: iconName,
                currency: settings.currency.rawValue, myName: String(cleanName.prefix(40))
            )
            settings.sharedName = cleanName
            settings.hasJoinedSharedGoal = true
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

struct JoinSharedGoalSheet: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    @State private var code = ""
    @State private var myName = ""
    @State private var saving = false
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("K7Q-29P", text: $code)
                        .textInputAutocapitalization(.characters)
                        .autocorrectionDisabled()
                        .font(.system(size: 22, weight: .bold, design: .monospaced))
                } header: { Text("Código de invitación") }
                NameField(name: $myName)
                if let errorMessage {
                    Text(errorMessage).foregroundColor(.dangerC).font(.footnote)
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Unirme con un código")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Unirme") { Task { await join() } }
                        .disabled(saving || InviteCode.normalize(code) == nil
                                  || myName.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear { myName = settings.sharedName }
        }
    }

    private func join() async {
        saving = true
        defer { saving = false }
        let cleanName = myName.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            _ = try await shared.join(code: code, myName: String(cleanName.prefix(40)))
            settings.sharedName = cleanName
            settings.hasJoinedSharedGoal = true
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

struct ContributeSheet: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @EnvironmentObject private var settings: AppSettings
    @Environment(\.dismiss) private var dismiss
    let goal: SharedGoal
    @State private var amountText = ""
    @State private var note = ""
    @State private var saving = false
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Monto", text: $amountText).keyboardType(.decimalPad)
                    TextField("Nota (opcional)", text: $note)
                } footer: {
                    if let errorMessage { Text(errorMessage).foregroundColor(.dangerC) }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Aportar")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Aportar") {
                        Task {
                            saving = true
                            defer { saving = false }
                            do {
                                let name = settings.sharedName.isEmpty ? "Yo" : settings.sharedName
                                try await shared.contribute(goal, amountCents: cents(parseAmount(amountText)),
                                                            note: note, myName: name)
                                dismiss()
                            } catch {
                                errorMessage = error.localizedDescription
                            }
                        }
                    }
                    .disabled(saving || parseAmount(amountText) <= 0)
                }
            }
        }
        .presentationDetents([.medium])
    }
}

struct EditSharedGoalSheet: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @Environment(\.dismiss) private var dismiss
    let goal: SharedGoal
    @State private var name = ""
    @State private var targetText = ""
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            Form {
                Section("Meta") {
                    TextField("Nombre", text: $name)
                    TextField("Monto", text: $targetText).keyboardType(.decimalPad)
                }
                if let errorMessage { Text(errorMessage).foregroundColor(.dangerC).font(.footnote) }
            }
            .scrollContentBackground(.hidden)
            .background(Color.bg.ignoresSafeArea())
            .navigationTitle("Editar meta")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Guardar") {
                        Task {
                            do {
                                try await shared.update(goal, name: name, targetCents: cents(parseAmount(targetText)))
                                dismiss()
                            } catch { errorMessage = error.localizedDescription }
                        }
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || parseAmount(targetText) <= 0)
                }
            }
            .onAppear {
                name = goal.name
                targetText = String(format: "%.2f", goal.target)
            }
        }
        .presentationDetents([.medium])
    }
}

// MARK: - Ajustes

struct SharedSettingsSection: View {
    @EnvironmentObject private var shared: SharedGoalsStore
    @EnvironmentObject private var settings: AppSettings
    @State private var editingName = false
    @State private var newName = ""
    @State private var confirmDelete = false
    @State private var message: String?

    var body: some View {
        if shared.isAvailable {
            VStack(alignment: .leading, spacing: 10) {
                Text("METAS COMPARTIDAS")
                    .font(.caption.weight(.bold)).tracking(1.2).foregroundColor(.mutedC)
                VStack(spacing: 0) {
                    Button { newName = settings.sharedName; editingName = true } label: {
                        row("person.2.fill", "Tu nombre en metas compartidas",
                            settings.sharedName.isEmpty ? "Sin definir" : settings.sharedName)
                    }
                    .buttonStyle(.plain)
                    Divider().padding(.leading, 52)
                    Button { confirmDelete = true } label: {
                        row("trash", "Borrar mis datos compartidos", "")
                    }
                    .buttonStyle(.plain)
                }
                .background(Color.surface)
                .clipShape(RoundedRectangle(cornerRadius: 22))
            }
            .alert("Tu nombre", isPresented: $editingName) {
                TextField("Nombre", text: $newName)
                Button("Cancelar", role: .cancel) { }
                Button("Guardar") {
                    let clean = String(newName.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40))
                    guard !clean.isEmpty else { return }
                    settings.sharedName = clean
                    Task { try? await shared.rename(to: clean) }
                }
            }
            .alert("¿Borrar tus datos compartidos?", isPresented: $confirmDelete) {
                Button("Cancelar", role: .cancel) { }
                Button("Borrar", role: .destructive) {
                    Task {
                        do {
                            try await shared.deleteMyData()
                            message = "Listo: se borraron tus aportes y saliste de tus metas compartidas."
                        } catch { message = error.localizedDescription }
                    }
                }
            } message: {
                Text("Se borran tus aportes, sales de las metas de otros y se eliminan las metas que creaste.")
            }
            .alert(message ?? "", isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) {
                Button("Aceptar", role: .cancel) { message = nil }
            }
        }
    }

    private func row(_ symbol: String, _ title: String, _ value: String) -> some View {
        HStack(spacing: 14) {
            Image(systemName: symbol)
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(.accentStrong)
                .frame(width: 24)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 16, design: .rounded)).foregroundColor(.textC)
                if !value.isEmpty {
                    Text(value).font(.system(size: 13, design: .rounded)).foregroundColor(.mutedC)
                }
            }
            Spacer()
            Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundColor(.mutedC2)
        }
        .padding(16)
        .contentShape(Rectangle())
    }
}
