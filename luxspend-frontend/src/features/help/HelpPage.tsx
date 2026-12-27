const helpTopics = [
  {
    question: 'Does LuxSpend connect to my bank?',
    answer: 'No. Accounts and transactions are entered manually; balances are not synchronized with a bank.',
  },
  {
    question: 'How are account balances calculated?',
    answer: 'Balances start with the account opening balance and include active income, expense, and transfer ledger activity. Transfers move money between accounts but are not income or expenses.',
  },
  {
    question: 'Do investments, goals, cards, or budgets change my account balance?',
    answer: 'No. These modules track information and progress only. They do not post account transactions.',
  },
  {
    question: 'What information can I save about a card?',
    answer: 'LuxSpend supports safe card metadata such as issuer, nickname, card type, and optional last four digits. Never enter a full card number, CVV, or PIN.',
  },
  {
    question: 'What does the transaction CSV export contain?',
    answer: 'The export includes all transactions matching the filters you last applied, not only the currently visible page.',
  },
  {
    question: 'Can I submit a support ticket here?',
    answer: 'Yes. Open Support to create a ticket or close it after the issue is resolved.',
  },
]

export function HelpPage() {
  return (
    <div className="page-container">
      <div className="page-heading">
        <div>
          <p className="eyebrow">Help center</p>
          <h1>Help &amp; FAQ</h1>
        </div>
      </div>
      <p className="page-description">
        Answers about the current manual-tracking features and how LuxSpend handles your financial records.
      </p>
      <section className="panel help-topics" aria-label="Frequently asked questions">
        {helpTopics.map((topic) => (
          <details key={topic.question}>
            <summary>{topic.question}</summary>
            <p>{topic.answer}</p>
          </details>
        ))}
      </section>
    </div>
  )
}
