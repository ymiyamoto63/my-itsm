module approval_scope

abstract sig Role {}
one sig Staff, Customer extends Role {}

sig Company {}
sig Organization { company: one Company }

sig User {
  role: one Role,
  var organizations: set Organization
}

fun companiesOf[u: User]: set Company { u.organizations.company }

one sig ItService { servedCompanies: set Company }
var sig ApprovingStaff in User {}
pred mayApprove[u: User] {
  u.role = Staff implies u in ApprovingStaff else some (companiesOf[u] & ItService.servedCompanies)
}

sig Request {
  reporter: one User,
  var sharedWith: lone Organization,
  var sharedWithCompany: lone Company
}

sig Approval {
  request: one Request,
  approvalsNeeded: one Int,
  var approvers: set User,
  var approvedBy: set User
}
var sig Pending in Approval {}

fact schema {
  all r: Request | lone request.r
  all a: Approval | a.approvalsNeeded >= 1 and a.approvalsNeeded <= 3
  always all r: Request | lone r.sharedWith + r.sharedWithCompany
  always all a: Approval | a.approvedBy in a.approvers
}

pred mayDecide[a: Approval, u: User] {
  u.role = Staff or a.request.reporter.role = Staff
  or some (companiesOf[u] & companiesOf[a.request.reporter])
}
fun deciding[a: Approval]: set User { { u: a.approvers | mayDecide[a, u] } }
fun needed[a: Approval]: Int { (a.approvalsNeeded < #deciding[a]) => a.approvalsNeeded else #deciding[a] }
fun countedApprovals[a: Approval]: set User { a.approvedBy & deciding[a] }
pred awaits[a: Approval, u: User] { u in deciding[a] - a.approvedBy }

pred approvalOpens {
  Pending = Approval
  no approvedBy
  all a: Approval | #a.approvers >= a.approvalsNeeded
  all a: Approval | all u: a.approvers | mayApprove[u]
  all r: Request | mayApprove[r.reporter] and r.reporter.role = Customer
  all r: Request | no r.sharedWith and no r.sharedWithCompany
}

pred approvalsStay { approvers' = approvers and approvedBy' = approvedBy and Pending' = Pending }
pred peopleStay { organizations' = organizations and ApprovingStaff' = ApprovingStaff }
pred sharingStays { sharedWith' = sharedWith and sharedWithCompany' = sharedWithCompany }

pred approve[a: Approval, u: User] {
  a in Pending and awaits[a, u] and mayApprove[u]
  plus[#countedApprovals[a], 1] >= needed[a] =>
    (Pending' = Pending - a and approvedBy' = approvedBy)
  else
    (Pending' = Pending and approvedBy' = approvedBy + a -> u)
  approvers' = approvers
  peopleStay and sharingStays
}

pred leaveOrganization[u: User, o: Organization] {
  u.role = Customer and o in u.organizations
  organizations' = organizations - u -> o and ApprovingStaff' = ApprovingStaff
  approvalsStay and sharingStays
}
pred joinOrganization[u: User, o: Organization] {
  u.role = Customer and o not in u.organizations
  organizations' = organizations + u -> o and ApprovingStaff' = ApprovingStaff
  approvalsStay and sharingStays
}

pred addApprover[a: Approval, u: User] {
  a in Pending and u not in a.approvers and #a.approvers < 3 and mayApprove[u]
  u.role = Staff or some (companiesOf[u] & companiesOf[a.request.reporter])
  approvers' = approvers + a -> u
  approvedBy' = approvedBy and Pending' = Pending
  peopleStay and sharingStays
}

pred removeApprover[a: Approval, u: User] {
  a in Pending and u in deciding[a] and u not in countedApprovals[a]
  minus[#deciding[a], 1] >= needed[a]
  approvers' = approvers - a -> u
  approvedBy' = approvedBy - a -> u and Pending' = Pending
  peopleStay and sharingStays
}

pred shareWithOrganization[r: Request, o: Organization] {
  o in r.reporter.organizations
  sharedWith' = sharedWith ++ r -> o and sharedWithCompany' = sharedWithCompany - r -> Company
  approvalsStay and peopleStay
}
pred shareWithCompany[r: Request, c: Company] {
  c in companiesOf[r.reporter]
  sharedWithCompany' = sharedWithCompany ++ r -> c and sharedWith' = sharedWith - r -> Organization
  approvalsStay and peopleStay
}

pred staffLosesApproval[u: User] {
  u in ApprovingStaff and ApprovingStaff' = ApprovingStaff - u and organizations' = organizations
  approvalsStay and sharingStays
}

pred nothingHappens { approvalsStay and peopleStay and sharingStays }

fact traces {
  approvalOpens
  always (
    nothingHappens
    or (some a: Approval, u: User | approve[a, u] or addApprover[a, u] or removeApprover[a, u])
    or (some u: User, o: Organization | leaveOrganization[u, o] or joinOrganization[u, o])
    or (some u: User | staffLosesApproval[u])
    or (some r: Request, o: Organization | shareWithOrganization[r, o])
    or (some r: Request, c: Company | shareWithCompany[r, c]))
}

pred someoneCanMoveItOn {
  always all a: Pending | (some u: User | awaits[a, u] and mayApprove[u]) and #countedApprovals[a] < needed[a]
}
pred shownAsStuck[a: Approval] {
  #countedApprovals[a] >= needed[a] or no ((deciding[a] - a.approvedBy) & { u: User | mayApprove[u] })
}
pred everyApproverMayDecideWhenItOpens { all a: Approval | deciding[a] = a.approvers }
pred nobodyMoves { always (organizations' = organizations and ApprovingStaff' = ApprovingStaff) }

assert openedApprovalHasSomeoneToDecide { all a: Approval | some deciding[a] }
check openedApprovalHasSomeoneToDecide for 3 but 1 Request, 1 Approval, 2 Company, 1..1 steps expect 1

assert waitingApprovalCanMoveOn { someoneCanMoveItOn }
check waitingApprovalCanMoveOn for 3 but 1 Request, 1 Approval, 2 Company, 1..6 steps expect 1

assert waitingApprovalCanMoveOnWhenItOpensWell { everyApproverMayDecideWhenItOpens implies someoneCanMoveItOn }
check waitingApprovalCanMoveOnWhenItOpensWell for 3 but 1 Request, 1 Approval, 2 Company, 1..6 steps expect 1

assert waitingApprovalCanMoveOnWhenNobodyMoves {
  (everyApproverMayDecideWhenItOpens and nobodyMoves) implies someoneCanMoveItOn
}
check waitingApprovalCanMoveOnWhenNobodyMoves for 3 but 1 Request, 1 Approval, 2 Company, 1..6 steps expect 0

assert sharingStaysWithinTheReportersCompanies {
  always all r: Request | (r.sharedWith.company + r.sharedWithCompany) in companiesOf[r.reporter]
}
check sharingStaysWithinTheReportersCompanies for 3 but 1 Request, 0 Approval, 2 Company, 1..4 steps expect 1

assert everyWaitingApprovalCanMoveOnOrIsShownAsStuck { always all a: Pending | shownAsStuck[a] or {
  (some u: User | awaits[a, u] and mayApprove[u]) and #countedApprovals[a] < needed[a] } }
check everyWaitingApprovalCanMoveOnOrIsShownAsStuck for 3 but 1 Request, 1 Approval, 2 Company, 1..6 steps expect 0

assert aStaffApproverAddedToAStuckApprovalCanDecide {
  always all a: Approval, s: User | (shownAsStuck[a] and s.role = Staff and addApprover[a, s])
    implies after (awaits[a, s] and mayApprove[s])
}
check aStaffApproverAddedToAStuckApprovalCanDecide for 3 but 1 Request, 1 Approval, 2 Company, 1..6 steps expect 0

run workflowApproverOfAnotherCompany {
  some a: Approval | a.approvers.role = Customer and no deciding[a]
    and some a.approvers.organizations and some a.request.reporter.organizations
    and not shownAsStuck[a]
} for 3 but 1 Request, 1 Approval, 2 Company, 1..1 steps expect 0

run approverLeavesAfterTheFirstApproval {
  some a: Approval, disj x, y: User - Approval.request.reporter {
    a.approvalsNeeded = 2 and a.approvers = x + y and x.role = Customer and y.role = Customer
    approve[a, x]
    after leaveOrganization[y, y.organizations]
    after after (a in Pending and (no u: User | awaits[a, u]) and not shownAsStuck[a])
  }
} for 3 but 1 Request, 1 Approval, 2 Company, 1..4 steps expect 0

run reporterLeaves {
  some a: Approval {
    a.approvalsNeeded = 1 and a.approvers.role = Customer and a.request.reporter not in a.approvers
    leaveOrganization[a.request.reporter, a.request.reporter.organizations]
    after (a in Pending and (no u: User | awaits[a, u]) and not shownAsStuck[a])
  }
} for 3 but 1 Request, 1 Approval, 2 Company, 1..3 steps expect 0

run onlyStaffApproverLosesApproval {
  some a: Approval {
    a.approvers.role = Staff and a.approvalsNeeded = #a.approvers
    staffLosesApproval[a.approvers]
    after (a in Pending and (no u: User | awaits[a, u] and mayApprove[u]) and not shownAsStuck[a])
  }
} for 3 but 1 Request, 1 Approval, 2 Company, 1..3 steps expect 0
