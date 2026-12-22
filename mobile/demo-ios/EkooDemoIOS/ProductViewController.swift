import EkooSDK
import SwiftUI
import UIKit

/// The widget in a UIKit screen.
final class ProductViewController: UIViewController {
	private let product: Product

	init(product: Product) {
		self.product = product
		super.init(nibName: nil, bundle: nil)
	}

	@available(*, unavailable)
	required init?(coder: NSCoder) {
		fatalError("init(coder:) is not used")
	}

	override func viewDidLoad() {
		super.viewDidLoad()
		view.backgroundColor = .systemBackground
		let stackView = addScrollingStackView()

		stackView.addArrangedSubview(label(product.name, style: .title2))
		stackView.addArrangedSubview(label(product.price, style: .title3))

		let widget = UIHostingController(
			rootView: EkooWidgetView(
				productId: product.ekooReference,
				locale: Shop.locale,
				variant: Shop.pageStyle,
				onEvent: logEvent
			)
		)
		// The height follows the widget: none without a review, more once it opens
		widget.sizingOptions = .intrinsicContentSize
		widget.view.backgroundColor = .clear
		addChild(widget)
		stackView.addArrangedSubview(widget.view)
		widget.didMove(toParent: self)

		stackView.addArrangedSubview(label(Shop.productDetails, style: .body))
	}

	private func addScrollingStackView() -> UIStackView {
		let scrollView = UIScrollView()
		scrollView.contentInsetAdjustmentBehavior = .always
		let stackView = UIStackView()
		stackView.axis = .vertical
		stackView.spacing = 16
		scrollView.translatesAutoresizingMaskIntoConstraints = false
		stackView.translatesAutoresizingMaskIntoConstraints = false
		view.addSubview(scrollView)
		scrollView.addSubview(stackView)
		NSLayoutConstraint.activate([
			scrollView.topAnchor.constraint(equalTo: view.topAnchor),
			scrollView.bottomAnchor.constraint(equalTo: view.bottomAnchor),
			scrollView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
			scrollView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
			stackView.topAnchor.constraint(equalTo: scrollView.contentLayoutGuide.topAnchor, constant: 16),
			stackView.bottomAnchor.constraint(equalTo: scrollView.contentLayoutGuide.bottomAnchor, constant: -16),
			stackView.leadingAnchor.constraint(equalTo: scrollView.frameLayoutGuide.leadingAnchor, constant: 16),
			stackView.trailingAnchor.constraint(equalTo: scrollView.frameLayoutGuide.trailingAnchor, constant: -16),
		])
		return stackView
	}

	private func label(_ text: String, style: UIFont.TextStyle) -> UILabel {
		let label = UILabel()
		label.text = text
		label.font = .preferredFont(forTextStyle: style)
		label.adjustsFontForContentSizeCategory = true
		label.numberOfLines = 0
		return label
	}
}

/// Only opens the UIKit screen from the SwiftUI menu of this sample.
struct UIKitProductScreen: UIViewControllerRepresentable {
	let product: Product

	func makeUIViewController(context: Context) -> ProductViewController { ProductViewController(product: product) }
	func updateUIViewController(_ viewController: ProductViewController, context: Context) {}
}
