import Foundation

/// Any JSON value, read as is: the v5 configs gain keys and values while the SDK is built, so they are read
/// leniently (an unknown key is ignored, an unknown value falls back to the default) instead of failing.
enum JSONValue: Decodable, Equatable, Sendable {
	case string(String)
	case number(Double)
	case bool(Bool)
	case object([String: JSONValue])
	case array([JSONValue])
	case null

	init(from decoder: Decoder) throws {
		let container = try decoder.singleValueContainer()
		if container.decodeNil() {
			self = .null
		} else if let value = try? container.decode(Bool.self) {
			self = .bool(value)
		} else if let value = try? container.decode(Double.self) {
			self = .number(value)
		} else if let value = try? container.decode(String.self) {
			self = .string(value)
		} else if let value = try? container.decode([String: JSONValue].self) {
			self = .object(value)
		} else if let value = try? container.decode([JSONValue].self) {
			self = .array(value)
		} else {
			self = .null
		}
	}

	subscript(key: String) -> JSONValue? {
		if case .object(let object) = self { return object[key] }
		return nil
	}

	var object: [String: JSONValue]? {
		if case .object(let object) = self { return object }
		return nil
	}

	/// The value as the web reads it in a template: a number or a boolean becomes its text.
	var string: String? {
		switch self {
		case .string(let value): return value
		case .number(let value):
			return value.rounded() == value && abs(value) < 1e15 ? String(Int(value)) : String(value)
		case .bool(let value): return value ? "true" : "false"
		default: return nil
		}
	}

	/// A number, or a text that is one (`"600"`, `"1.2"`): the editor stores some of both.
	var number: Double? {
		switch self {
		case .number(let value): return value
		case .string(let value): return Double(value.trimmingCharacters(in: .whitespaces))
		default: return nil
		}
	}

	var bool: Bool? {
		if case .bool(let value) = self { return value }
		return nil
	}

	/// A non-empty object, as the web's `Object.keys(config).length`.
	var filledObject: [String: JSONValue]? {
		guard let object, !object.isEmpty else { return nil }
		return object
	}
}
