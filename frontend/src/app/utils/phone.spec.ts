import { maskPhoneInput } from './phone';

describe('maskPhoneInput', () => {
	it('formats empty, short, landline, mobile, and truncated inputs', () => {
		expect(maskPhoneInput('')).toEqual({ digits: '', masked: '' });
		expect(maskPhoneInput('8')).toEqual({ digits: '8', masked: '(8' });
		expect(maskPhoneInput('85')).toEqual({ digits: '85', masked: '(85' });
		expect(maskPhoneInput('859999')).toEqual({ digits: '859999', masked: '(85) 9999' });
		expect(maskPhoneInput('8533334444')).toEqual({ digits: '8533334444', masked: '(85) 3333-4444' });
		expect(maskPhoneInput('85988887777')).toEqual({
			digits: '85988887777',
			masked: '(85) 98888-7777',
		});
		expect(maskPhoneInput('(85) 98888-777799')).toEqual({
			digits: '85988887777',
			masked: '(85) 98888-7777',
		});
	});
});
