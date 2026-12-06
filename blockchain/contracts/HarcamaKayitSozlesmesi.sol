
// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

contract HarcamaKayitSozlesmesi {
    address public immutable owner;

    struct Proposal {
        uint256 institutionId;
        uint256 campaignId;
        uint256 amountWei;
        address recipient;
        bytes32 evidenceHash;
        address proposer;
        bool exists;
        bool recorded;
        bool cancelled;
    }

    mapping(uint256 => mapping(address => bool)) public institutionManagers;
    mapping(address => bool) public expenseApprovers;
    mapping(uint256 => Proposal) private proposals;

    event InstitutionManagerSet(
        uint256 indexed institutionId,
        address indexed manager,
        bool authorized
    );

    event ExpenseApproverSet(
        address indexed approver,
        bool authorized
    );

    event ExpenseProposed(
        uint256 indexed expenseId,
        uint256 indexed institutionId,
        uint256 indexed campaignId,
        uint256 amountWei,
        address recipient,
        bytes32 evidenceHash,
        address proposer
    );

    event ExpenseCancelled(
        uint256 indexed expenseId,
        uint256 indexed institutionId,
        uint256 indexed campaignId,
        address proposer,
        address cancelledBy,
        uint256 cancelledAt
    );

    event ExpenseRecorded(
        uint256 indexed expenseId,
        uint256 indexed campaignId,
        address indexed recipient,
        uint256 institutionId,
        uint256 amountWei,
        bytes32 evidenceHash,
        address proposer,
        address approver,
        uint256 recordedAt
    );

    constructor() {
        owner = msg.sender;
    }

    modifier onlyOwner() {
        require(msg.sender == owner, "Unauthorized owner");
        _;
    }

    function setInstitutionManager(
        uint256 institutionId,
        address manager,
        bool authorized
    ) external onlyOwner {
        require(institutionId > 0, "Invalid institution");
        require(manager != address(0), "Invalid manager");

        institutionManagers[institutionId][manager] = authorized;

        emit InstitutionManagerSet(
            institutionId,
            manager,
            authorized
        );
    }

    function setExpenseApprover(
        address approver,
        bool authorized
    ) external onlyOwner {
        require(approver != address(0), "Invalid approver");

        expenseApprovers[approver] = authorized;

        emit ExpenseApproverSet(approver, authorized);
    }

    function proposeExpense(
        uint256 expenseId,
        uint256 institutionId,
        uint256 campaignId,
        uint256 amountWei,
        address recipient,
        bytes32 evidenceHash
    ) external {
        require(expenseId > 0, "Invalid expense");
        require(
            institutionId > 0 && campaignId > 0,
            "Invalid relation"
        );
        require(amountWei > 0, "Invalid amount");
        require(recipient != address(0), "Invalid recipient");
        require(evidenceHash != bytes32(0), "Missing evidence");

        require(
            institutionManagers[institutionId][msg.sender],
            "Unauthorized institution manager"
        );

        // Önceden kullanılmış ID tekrar kullanılamaz.
        require(
            !proposals[expenseId].exists,
            "Expense ID already used"
        );

        proposals[expenseId] = Proposal({
            institutionId: institutionId,
            campaignId: campaignId,
            amountWei: amountWei,
            recipient: recipient,
            evidenceHash: evidenceHash,
            proposer: msg.sender,
            exists: true,
            recorded: false,
            cancelled: false
        });

        emit ExpenseProposed(
            expenseId,
            institutionId,
            campaignId,
            amountWei,
            recipient,
            evidenceHash,
            msg.sender
        );
    }

    function cancelExpense(uint256 expenseId) external {
        Proposal storage proposal = proposals[expenseId];

        require(proposal.exists, "Expense proposal not found");
        require(!proposal.recorded, "Expense already recorded");
        require(!proposal.cancelled, "Expense already cancelled");

        // Yalnızca ilgili kurumun yetkili yöneticisi iptal edebilir.
        require(
            institutionManagers[proposal.institutionId][msg.sender],
            "Unauthorized institution manager"
        );

        proposal.cancelled = true;

        emit ExpenseCancelled(
            expenseId,
            proposal.institutionId,
            proposal.campaignId,
            proposal.proposer,
            msg.sender,
            block.timestamp
        );
    }

    function approveExpense(uint256 expenseId) external {
        Proposal storage proposal = proposals[expenseId];

        require(proposal.exists, "Expense proposal not found");
        require(!proposal.cancelled, "Expense already cancelled");
        require(!proposal.recorded, "Expense already recorded");

        require(
            expenseApprovers[msg.sender],
            "Unauthorized expense approver"
        );

        require(
            msg.sender != proposal.proposer,
            "Self approval forbidden"
        );

        proposal.recorded = true;

        emit ExpenseRecorded(
            expenseId,
            proposal.campaignId,
            proposal.recipient,
            proposal.institutionId,
            proposal.amountWei,
            proposal.evidenceHash,
            proposal.proposer,
            msg.sender,
            block.timestamp
        );
    }

    function getExpenseProposal(uint256 expenseId)
        external
        view
        returns (
            uint256 institutionId,
            uint256 campaignId,
            uint256 amountWei,
            address recipient,
            bytes32 evidenceHash,
            address proposer,
            bool exists,
            bool recorded,
            bool cancelled
        )
    {
        Proposal storage proposal = proposals[expenseId];

        return (
            proposal.institutionId,
            proposal.campaignId,
            proposal.amountWei,
            proposal.recipient,
            proposal.evidenceHash,
            proposal.proposer,
            proposal.exists,
            proposal.recorded,
            proposal.cancelled
        );
    }
}
