//
//  BackupSection.swift
//  Ahorro
//
//  «Guardar en un archivo» y «Recuperar desde un archivo», como en Android:
//  una copia de todas las metas en JSON que se guarda donde quieras
//  (Archivos, iCloud Drive, AirDrop…).
//

import SwiftUI
import UniformTypeIdentifiers

struct GoalsBackupDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }
    var data: Data

    init(data: Data) { self.data = data }

    init(configuration: ReadConfiguration) throws {
        data = configuration.file.regularFileContents ?? Data()
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}

private struct GoalsBackup: Codable {
    var app = "Ahorro"
    var version = 1
    var createdAt = Date()
    var goals: [Goal]
}

struct BackupSection: View {
    @EnvironmentObject private var store: Store
    @State private var exportDocument: GoalsBackupDocument?
    @State private var showingExporter = false
    @State private var showingImporter = false
    @State private var message: String?

    private var fileName: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        return "Ahorro copia \(formatter.string(from: Date()))"
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("TUS METAS, A SALVO")
                .font(.caption.weight(.bold)).tracking(1.2).foregroundColor(.mutedC)
            VStack(spacing: 0) {
                Button { export() } label: {
                    row("square.and.arrow.up", "Guardar en un archivo", "Una copia que tú guardas donde quieras")
                }
                .buttonStyle(.plain)
                Divider().padding(.leading, 52)
                Button { showingImporter = true } label: {
                    row("square.and.arrow.down", "Recuperar desde un archivo", "Trae tus metas de una copia anterior")
                }
                .buttonStyle(.plain)
            }
            .background(Color.surface)
            .clipShape(RoundedRectangle(cornerRadius: 22))
        }
        .fileExporter(isPresented: $showingExporter, document: exportDocument, contentType: .json,
                      defaultFilename: fileName) { result in
            if case .success = result { message = "Copia guardada." }
        }
        .fileImporter(isPresented: $showingImporter, allowedContentTypes: [.json]) { result in
            guard case .success(let url) = result else { return }
            restore(from: url)
        }
        .alert(message ?? "", isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) {
            Button("Aceptar", role: .cancel) { message = nil }
        }
    }

    private func export() {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        guard let data = try? encoder.encode(GoalsBackup(goals: store.goals)) else {
            message = "No se pudo crear la copia."
            return
        }
        exportDocument = GoalsBackupDocument(data: data)
        showingExporter = true
    }

    private func restore(from url: URL) {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        guard let data = try? Data(contentsOf: url),
              let backup = try? decoder.decode(GoalsBackup.self, from: data) else {
            message = "Ese archivo no es una copia de Ahorro."
            return
        }
        let count = store.restore(backup.goals)
        message = "Listo: se recuperaron \(count) meta\(count == 1 ? "" : "s")."
    }

    private func row(_ symbol: String, _ title: String, _ subtitle: String) -> some View {
        HStack(spacing: 14) {
            Image(systemName: symbol)
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(.accentStrong)
                .frame(width: 24)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 16, design: .rounded)).foregroundColor(.textC)
                Text(subtitle).font(.system(size: 13, design: .rounded)).foregroundColor(.mutedC)
            }
            Spacer()
            Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundColor(.mutedC2)
        }
        .padding(16)
        .contentShape(Rectangle())
    }
}
