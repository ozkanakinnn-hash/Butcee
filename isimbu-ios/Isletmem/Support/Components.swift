import SwiftUI

struct BadgeView: View {
    enum Kind { case success, warning, error, info, neutral }
    let text: String
    let kind: Kind

    private var colors: (Color, Color) {
        switch kind {
        case .success: return (Palette.success, Palette.success.opacity(0.14))
        case .warning: return (Palette.warning, Palette.warning.opacity(0.14))
        case .error: return (Palette.error, Palette.error.opacity(0.14))
        case .info: return (Palette.primary, Palette.primarySoft)
        case .neutral: return (Palette.textSecondary, Palette.surfaceSecondary)
        }
    }

    var body: some View {
        Text(text)
            .font(.caption.weight(.semibold))
            .foregroundStyle(colors.0)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(colors.1)
            .clipShape(Capsule())
            .lineLimit(1)
    }
}

extension OrderStatus {
    var badgeKind: BadgeView.Kind {
        switch self {
        case .new, .confirmed: return .info
        case .awaitingProduction, .inProduction: return .warning
        case .ready, .delivered: return .success
        case .outForDelivery: return .info
        case .cancelled: return .neutral
        }
    }
}

struct KpiTile: View {
    let label: String
    let value: String
    var color: Color = Palette.textPrimary

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.caption)
                .foregroundStyle(Palette.textSecondary)
                .lineLimit(1)
            Text(value)
                .font(.title3.weight(.bold))
                .foregroundStyle(color)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.surface)
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).stroke(Palette.border, lineWidth: 0.75))
    }
}

struct EmptyStateView: View {
    let symbol: String
    let title: String
    let message: String

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: symbol)
                .font(.system(size: 40))
                .foregroundStyle(Palette.primary)
            Text(title).font(.headline).foregroundStyle(Palette.textPrimary)
            Text(message)
                .font(.subheadline)
                .multilineTextAlignment(.center)
                .foregroundStyle(Palette.textSecondary)
        }
        .padding(32)
        .frame(maxWidth: .infinity)
    }
}

struct InitialsAvatar: View {
    let name: String
    var body: some View {
        Text(Fmt.initials(name))
            .font(.footnote.weight(.semibold))
            .foregroundStyle(Palette.primary)
            .frame(width: 38, height: 38)
            .background(Palette.primarySoft)
            .clipShape(Circle())
    }
}

struct SectionTitle: View {
    let text: String
    var color: Color = Palette.textSecondary
    var body: some View {
        Text(text)
            .font(.footnote.weight(.semibold))
            .foregroundStyle(color)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 4)
    }
}

struct PrimaryButton: View {
    let title: String
    var systemImage: String? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let systemImage { Image(systemName: systemImage) }
                Text(title).fontWeight(.semibold)
            }
            .frame(maxWidth: .infinity, minHeight: 48)
            .foregroundStyle(Color.white)
            .background(
                LinearGradient(colors: [Palette.primary, Palette.primaryLight],
                               startPoint: .topLeading, endPoint: .bottomTrailing)
            )
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
    }
}

struct FieldRow: View {
    let title: String
    @Binding var text: String
    var keyboard: UIKeyboardType = .default
    var axis: Axis = .horizontal

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption).foregroundStyle(Palette.textSecondary)
            TextField("", text: $text, axis: axis)
                .keyboardType(keyboard)
                .padding(12)
                .background(Palette.surfaceSecondary)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
    }
}

struct ScreenBackground: ViewModifier {
    func body(content: Content) -> some View {
        ZStack {
            Palette.background.ignoresSafeArea()
            content
        }
    }
}

extension View {
    func screenBackground() -> some View { modifier(ScreenBackground()) }
}
