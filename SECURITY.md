# Security policy

Lirih is pre-alpha and has not been audited. Please don't rely on it for anything sensitive yet.

## Reporting a vulnerability

Please **do not** open a public issue, discussion or pull request for a security problem.

Use GitHub's private vulnerability reporting: open the **Security** tab of this repository and choose **Report a vulnerability**. A dedicated security contact address will be added here before the first public release.

Include, if you can:

- what an attacker can do and what they need first (network position, a stolen device, a malicious server)
- steps or a proof of concept
- the commit, app version and platform

## What to expect

- We acknowledge reports within 3 working days.
- We share a first assessment within 10 working days.
- We agree on a disclosure date with you. The default is 90 days after the report, sooner once a fix ships.
- We credit you in the release notes unless you prefer not to be named.

## In scope

- The protocol and crypto in `spec/` and `packages/lirih_core`
- The apps in `apps/`
- `lirih-server` and the files in `deploy/`
- Anything that lets the server read notes, add a device, reorder or roll back history without the client noticing

## Out of scope

- A device that is already unlocked and in the attacker's hands, or already running malware
- Coercion of the user
- Self-hosted servers that changed the code or deployment
- Denial of service through sheer volume, and missing rate limits on test deployments
- Social engineering of maintainers

## Safe harbor

We won't pursue legal action for good-faith research that follows this policy, avoids other people's data, and doesn't degrade the hosted service.
